import { apiRequest, object } from './api';
import { authState } from './auth';
import { parseDashboardCache, parseDashboardSnapshot, type DashboardCache } from './dashboard';
import { decryptRelay } from './relay-crypto';
import { confirmProgressAction } from './actions/queue';
import { parseActionReceipt } from './actions/contract';
import { confirmReflection, REFLECTION_CACHE } from './reflection/queue';
import { parseReflectionReceipt, parseReflectionSnapshot, type ReflectionCache } from './reflection/contract';
import { parseSettingsCache, parseSettingsSnapshot, type SettingsCache } from './settings/contract';
import { parseSwapsCache, parseSwapsSnapshot, type SwapsCache } from './swaps/contract';

const INBOX = 'clemRelayInbox';
const CURSOR = 'clemRelayCursor';
const DASHBOARD = 'clemDashboardSummary';
const SETTINGS = 'clemSettingsCache';
const SWAPS = 'clemSwapsCache';
const KEY = 'clemRelayKey';
const CONFIRMATION = 'clemRelayConfirmation';

type Envelope = { id: string; senderDeviceId: string; sequence: number; nonce: string; ciphertext: string };
type Inbox = { accountId: string; messages: Envelope[] };
let work: Promise<unknown> = Promise.resolve();

function serialize<T>(task: () => Promise<T>): Promise<T> {
  const next = work.then(task, task);
  work = next.catch(() => undefined);
  return next;
}

function envelope(value: unknown): Envelope {
  const row = object(value);
  if (typeof row.id !== 'string' || typeof row.senderDeviceId !== 'string'
      || typeof row.sequence !== 'number' || !Number.isSafeInteger(row.sequence) || row.sequence < 1
      || typeof row.nonce !== 'string' || typeof row.ciphertext !== 'string'
      || row.nonce.length > 24 || row.ciphertext.length > 350_000) throw new Error('Invalid relay envelope');
  return { id: row.id, senderDeviceId: row.senderDeviceId, sequence: row.sequence,
    nonce: row.nonce, ciphertext: row.ciphertext };
}

async function savedInbox(accountId: string): Promise<Inbox> {
  const value: unknown = (await browser.storage.local.get(INBOX))[INBOX];
  if (!value || typeof value !== 'object' || Array.isArray(value)) return { accountId, messages: [] };
  const row = value as Record<string, unknown>;
  if (row.accountId !== accountId || !Array.isArray(row.messages)) return { accountId, messages: [] };
  return { accountId, messages: row.messages.map(envelope) };
}

async function savedCursor(accountId: string): Promise<number> {
  const value: unknown = (await browser.storage.local.get(CURSOR))[CURSOR];
  if (!value || typeof value !== 'object' || Array.isArray(value)) return 0;
  const row = value as Record<string, unknown>;
  return row.accountId === accountId && typeof row.cursor === 'number'
      && Number.isSafeInteger(row.cursor) && row.cursor >= 0 ? row.cursor : 0;
}

export function receiveRelay(): Promise<void> {
  return serialize(async () => {
    const { session, confirmation } = await authState();
    if (!session || confirmation) return;
    const saved = await browser.storage.local.get([KEY, CONFIRMATION]);
    if (typeof saved[KEY] !== 'string' || saved[CONFIRMATION]) return;
    const key = saved[KEY] as string;
    let cursor = await savedCursor(session.user.id);
    await apiRequest('/api/v1/relay/acknowledgments', 'POST', { cursor }, session.accessToken);
    let hasMore = false;
    do {
      const page = object(await apiRequest(`/api/v1/relay/messages?after=${cursor}&limit=100`,
        'GET', undefined, session.accessToken));
      if (!Array.isArray(page.messages) || typeof page.hasMore !== 'boolean'
          || typeof page.nextCursor !== 'number' || !Number.isSafeInteger(page.nextCursor)
          || page.nextCursor < cursor || page.messages.length > 100) throw new Error('Invalid relay page');
      const nextCursor = page.nextCursor as number;
      const received = page.messages.map(envelope);
      if (received.some(message => message.sequence <= cursor || message.sequence > nextCursor))
        throw new Error('Invalid relay sequence');
      if (page.hasMore && nextCursor === cursor) throw new Error('Relay page did not advance');
      if (nextCursor > cursor) {
        const inbox = await savedInbox(session.user.id);
        const ids = new Set(inbox.messages.map(message => message.id));
        for (const message of received) if (!ids.has(message.id)) {
          inbox.messages.push(message);
          ids.add(message.id);
        }
        if (inbox.messages.length > 5_000) throw new Error('Local relay inbox is full');
        await browser.storage.local.set({ [INBOX]: inbox }); // Persist before moving the cursor.
        await browser.storage.local.set({ [CURSOR]: { accountId: session.user.id, cursor: nextCursor } });
        cursor = nextCursor;
        await apiRequest('/api/v1/relay/acknowledgments', 'POST', { cursor }, session.accessToken);
      }
      hasMore = page.hasMore;
    } while (hasMore);
    await dispatchInbox(session.user.id, session.deviceId, session.accessToken, key);
  });
}

async function dispatchInbox(accountId: string, deviceId: string, token: string, key: string): Promise<void> {
  const inbox = await savedInbox(accountId);
  if (!inbox.messages.length) return;
  const response = object(await apiRequest('/api/v1/devices', 'GET', undefined, token));
  if (!Array.isArray(response.devices)) throw new Error('Invalid device list');
  const androidIds = new Set(response.devices.map(object).filter(device => device.platform === 'ANDROID')
    .map(device => device.id).filter((id): id is string => typeof id === 'string'));
  for (const message of inbox.messages) {
    let payload: unknown;
    try { payload = await decryptRelay(key, message.id, message.senderDeviceId, deviceId,
      message.nonce, message.ciphertext); }
    catch (error) {
      console.warn(`[ClemRelay] stage=decrypt type=${error instanceof Error ? error.name : 'Unknown'}`);
      continue; // Keep ciphertext in the durable inbox for recovery.
    }
    if (!payload || typeof payload !== 'object' || Array.isArray(payload)) continue;
    const row = payload as Record<string, unknown>;
    if (row.type !== 'DASHBOARD_SNAPSHOT' && row.type !== 'ACTION_APPLIED'
        && row.type !== 'REFLECTION_SNAPSHOT' && row.type !== 'REFLECTION_APPLIED'
        && row.type !== 'SETTINGS_SNAPSHOT' && row.type !== 'SWAPS_SNAPSHOT') continue;
    if (row.type === 'DASHBOARD_SNAPSHOT' && androidIds.has(message.senderDeviceId)) {
      try {
        const parsed = parseDashboardSnapshot(payload);
        const prior = parseDashboardCache((await browser.storage.local.get(DASHBOARD))[DASHBOARD], accountId);
        if (!prior || Date.parse(parsed.generatedAt) > Date.parse(prior.generatedAt)) {
          const currentSession = (await authState()).session;
          if (currentSession?.user.id !== accountId || currentSession.deviceId !== deviceId) return;
          const cache: DashboardCache = { accountId, senderDeviceId: message.senderDeviceId,
            generatedAt: parsed.generatedAt, receivedAt: new Date().toISOString(), summary: parsed.summary };
          await browser.storage.local.set({ [DASHBOARD]: cache });
        }
      } catch (error) {
        console.warn(`[ClemDashboard] stage=validate type=${error instanceof Error ? error.name : 'Unknown'}`);
      }
    } else if (row.type === 'ACTION_APPLIED' && androidIds.has(message.senderDeviceId)) {
      try {
        const receipt = parseActionReceipt(payload);
        await confirmProgressAction(accountId, receipt.actionId, receipt.appliedAt);
      } catch (error) {
        console.warn(`[ClemActions] stage=confirm type=${error instanceof Error ? error.name : 'Unknown'}`);
      }
    } else if (row.type === 'REFLECTION_SNAPSHOT' && androidIds.has(message.senderDeviceId)) {
      try {
        const snapshot = parseReflectionSnapshot(payload);
        const stored: unknown = (await browser.storage.local.get(REFLECTION_CACHE))[REFLECTION_CACHE];
        const prior = stored && typeof stored === 'object' && !Array.isArray(stored)
          ? stored as Partial<ReflectionCache> : null;
        if (prior?.accountId !== accountId || typeof prior.generatedAt !== 'string'
            || Date.parse(snapshot.generatedAt) > Date.parse(prior.generatedAt)) {
          const currentSession = (await authState()).session;
          if (currentSession?.user.id !== accountId || currentSession.deviceId !== deviceId) return;
          await browser.storage.local.set({ [REFLECTION_CACHE]: { accountId,
            receivedAt: new Date().toISOString(), ...snapshot } satisfies ReflectionCache });
        }
      } catch (error) {
        console.warn(`[ClemReflection] stage=validate type=${error instanceof Error ? error.name : 'Unknown'}`);
      }
    } else if (row.type === 'REFLECTION_APPLIED' && androidIds.has(message.senderDeviceId)) {
      try {
        const receipt = parseReflectionReceipt(payload);
        await confirmReflection(accountId, receipt.id, receipt.appliedAt);
      } catch (error) {
        console.warn(`[ClemReflection] stage=confirm type=${error instanceof Error ? error.name : 'Unknown'}`);
      }
    } else if (row.type === 'SETTINGS_SNAPSHOT' && androidIds.has(message.senderDeviceId)) {
      try {
        const snapshot = parseSettingsSnapshot(payload);
        const prior = parseSettingsCache((await browser.storage.local.get(SETTINGS))[SETTINGS], accountId);
        if (!prior || message.sequence > prior.sequence) {
          const currentSession = (await authState()).session;
          if (currentSession?.user.id !== accountId || currentSession.deviceId !== deviceId) return;
          await browser.storage.local.set({ [SETTINGS]: { accountId,
            senderDeviceId: message.senderDeviceId, sequence: message.sequence,
            receivedAt: new Date().toISOString(), ...snapshot } satisfies SettingsCache });
        }
      } catch (error) {
        console.warn(`[ClemSettings] stage=validate type=${error instanceof Error ? error.name : 'Unknown'}`);
      }
    } else if (row.type === 'SWAPS_SNAPSHOT' && androidIds.has(message.senderDeviceId)) {
      try {
        const snapshot = parseSwapsSnapshot(payload);
        const prior = parseSwapsCache((await browser.storage.local.get(SWAPS))[SWAPS], accountId);
        if (!prior || message.sequence > prior.sequence) {
          const currentSession = (await authState()).session;
          if (currentSession?.user.id !== accountId || currentSession.deviceId !== deviceId) return;
          await browser.storage.local.set({ [SWAPS]: { accountId,
            senderDeviceId: message.senderDeviceId, sequence: message.sequence,
            receivedAt: new Date().toISOString(), ...snapshot } satisfies SwapsCache });
        }
      } catch (error) {
        console.warn(`[ClemSwaps] stage=validate type=${error instanceof Error ? error.name : 'Unknown'}`);
      }
    }
    const current = await savedInbox(accountId);
    await browser.storage.local.set({ [INBOX]: { accountId,
      messages: current.messages.filter(item => item.id !== message.id) } });
  }
}
