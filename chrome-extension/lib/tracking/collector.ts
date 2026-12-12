import { authState } from '../auth';
import { enqueueForAndroid } from '../relay';
import { advanceTracking, emptyTracking, type BrowserPatternEvent, type TrackingState } from './rules';
import { siteFromUrl } from './sites';
import { classifySite } from './sites';
import { parseSettingsCache } from '../settings/contract';
import { offerNudges } from '../nudges/queue';

const STATE_KEY = 'clemTrackingState';
const PENDING_KEY = 'clemTrackingPending';
let work: Promise<unknown> = Promise.resolve();

function serialize<T>(task: () => Promise<T>): Promise<T> {
  const next = work.then(task, task);
  work = next.catch(() => undefined);
  return next;
}

function savedState(value: unknown, accountId: string): TrackingState {
  if (!value || typeof value !== 'object' || Array.isArray(value)) return emptyTracking(accountId);
  const row = value as Record<string, unknown>;
  if (row.accountId !== accountId || !Array.isArray(row.visits)
      || typeof row.lastSwitchEventAt !== 'number') return emptyTracking(accountId);
  const visits = row.visits.filter((visit): visit is TrackingState['visits'][number] =>
    typeof visit === 'object' && visit !== null && typeof visit.site === 'string'
    && typeof visit.startedAt === 'number' && typeof visit.durationMs === 'number');
  const active = row.active && typeof row.active === 'object' && !Array.isArray(row.active)
    ? row.active as Record<string, unknown> : null;
  const safeActive = active && typeof active.site === 'string' && typeof active.startedAt === 'number'
    && typeof active.observedAt === 'number' && typeof active.durationMs === 'number'
    && typeof active.emitted15 === 'boolean' && typeof active.emitted30 === 'boolean'
    ? active as TrackingState['active'] : null;
  return { accountId, visits, active: safeActive, lastSwitchEventAt: row.lastSwitchEventAt };
}

function savedPending(value: unknown): BrowserPatternEvent[] {
  if (!Array.isArray(value)) return [];
  return value.filter((row): row is BrowserPatternEvent => typeof row === 'object' && row !== null
    && row.version === 1 && row.type === 'PATTERN_EVENT' && typeof row.id === 'string');
}

async function focusedSite(): Promise<{ site: string | null; countPreviousTime: boolean }> {
  const idle = await browser.idle.queryState(60);
  if (idle !== 'active') return { site: null, countPreviousTime: false };
  const window = await browser.windows.getLastFocused({ populate: true });
  if (!window.focused || window.type !== 'normal') return { site: null, countPreviousTime: true };
  const active = window.tabs?.find(tab => tab.active);
  return { site: siteFromUrl(active?.url), countPreviousTime: true };
}

export async function observeBrowser(): Promise<void> {
  await serialize(async () => {
    const { site, countPreviousTime } = await focusedSite();
    const { session, confirmation } = await authState();
    if (!session || confirmation) return;
    const saved = await browser.storage.local.get([STATE_KEY, PENDING_KEY, 'clemSettingsCache']);
    const state = savedState(saved[STATE_KEY], session.user.id);
    const pending = savedPending(saved[PENDING_KEY]);
    const settings = parseSettingsCache(saved.clemSettingsCache, session.user.id);
    const classes = new Map(settings?.sites.map(row => [row.site,
      { riskLevel: row.riskLevel, categoryCode: row.categoryCode }] as const) ?? []);
    const result = advanceTracking(state, site, Date.now(), countPreviousTime,
      host => classifySite(host, classes));
    await browser.storage.local.set({ [STATE_KEY]: result.state,
      [PENDING_KEY]: [...pending, ...result.events] });
    if (result.events.length) {
      try {
        await offerNudges(session.user.id, result.events, site,
          result.state.active?.startedAt ?? null, settings?.nudgePolicy ?? null);
      } catch (error) {
        console.warn(`[ClemNudges] stage=offer type=${error instanceof Error ? error.name : 'Unknown'}`);
      }
    }
    await flushInside();
  });
}

export function flushPatternEvents(): Promise<void> { return serialize(flushInside); }

async function flushInside(): Promise<void> {
  const { session, confirmation } = await authState();
  if (!session || confirmation) return;
  const saved = await browser.storage.local.get(PENDING_KEY);
  const pending = savedPending(saved[PENDING_KEY]);
  for (const event of pending) {
    try { await enqueueForAndroid(event); }
    catch (error) {
      console.warn(`[ClemTracking] stage=encrypt-queue type=${error instanceof Error ? error.name : 'Unknown'}`);
      return; // Keep the readable local event until ciphertext is durable.
    }
    const latest = savedPending((await browser.storage.local.get(PENDING_KEY))[PENDING_KEY]);
    await browser.storage.local.set({ [PENDING_KEY]: latest.filter(item => item.id !== event.id) });
  }
}
