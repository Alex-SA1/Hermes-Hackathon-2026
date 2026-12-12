import { authState } from '../auth';
import { enqueueForAndroid } from '../relay';
import { makeProgressAction, type ProgressActionKind } from './contract';

const KEY = 'clemProgressActions';
const MAX_SAVED = 100;
const KEEP_CONFIRMED_MS = 7 * 24 * 60 * 60 * 1000;

export type QueuedAction = {
  id: string;
  actionType: ProgressActionKind;
  occurredAt: string;
  activity: string | null;
  minutes: number | null;
  stage: 'DRAFT' | 'AWAITING_PHONE' | 'CONFIRMED';
  confirmedAt: string | null;
};

type Saved = { accountId: string; actions: QueuedAction[] };
let work: Promise<unknown> = Promise.resolve();

function serialize<T>(task: () => Promise<T>): Promise<T> {
  const next = work.then(task, task);
  work = next.catch(() => undefined);
  return next;
}

function validAction(value: unknown): value is QueuedAction {
  if (!value || typeof value !== 'object' || Array.isArray(value)) return false;
  const row = value as Record<string, unknown>;
  const uuid = /^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$/i;
  const time = (text: unknown) => typeof text === 'string'
    && /^\d{4}-\d{2}-\d{2}T\d{2}:\d{2}:\d{2}(?:\.\d+)?Z$/.test(text)
    && !Number.isNaN(Date.parse(text));
  return typeof row.id === 'string' && uuid.test(row.id) && time(row.occurredAt)
    && (row.actionType === 'URGE_RESISTED' || row.actionType === 'HABIT_SWAP')
    && (row.stage === 'DRAFT' || row.stage === 'AWAITING_PHONE' || row.stage === 'CONFIRMED')
    && (row.stage === 'CONFIRMED' ? time(row.confirmedAt) : row.confirmedAt === null)
    && (row.actionType === 'URGE_RESISTED'
      ? row.activity === null && row.minutes === null
      : typeof row.activity === 'string' && row.activity.trim() === row.activity
        && row.activity.length >= 1 && row.activity.length <= 120
        && typeof row.minutes === 'number' && Number.isInteger(row.minutes)
        && row.minutes >= 1 && row.minutes <= 240);
}

async function saved(accountId: string): Promise<Saved> {
  const value: unknown = (await browser.storage.local.get(KEY))[KEY];
  if (!value || typeof value !== 'object' || Array.isArray(value)) return { accountId, actions: [] };
  const row = value as Record<string, unknown>;
  return row.accountId === accountId && Array.isArray(row.actions)
    ? { accountId, actions: row.actions.filter(validAction) } : { accountId, actions: [] };
}

function current(actions: QueuedAction[]): QueuedAction[] {
  const now = Date.now();
  const recentConfirmed = actions.filter(row => row.stage === 'CONFIRMED' && row.confirmedAt !== null
    && now - Date.parse(row.confirmedAt) < KEEP_CONFIRMED_MS).slice(-10);
  const keep = new Set(recentConfirmed.map(row => row.id));
  return actions.filter(row => row.stage !== 'CONFIRMED' || keep.has(row.id));
}

export async function visibleActions(accountId: string): Promise<QueuedAction[]> {
  return current((await saved(accountId)).actions).slice(-3).reverse();
}

export function createProgressAction(input: unknown): Promise<string> {
  return serialize(async () => {
    const payload = makeProgressAction(input, crypto.randomUUID(), new Date().toISOString());
    const { session, confirmation } = await authState();
    if (!session || confirmation) throw new Error('Finish connecting this browser first');
    const state = await saved(session.user.id);
    state.actions = current(state.actions);
    if (state.actions.filter(row => row.stage !== 'CONFIRMED').length >= MAX_SAVED)
      throw new Error('Too many actions are waiting for your phone');
    const action: QueuedAction = { id: payload.id, actionType: payload.actionType,
      occurredAt: payload.occurredAt, activity: payload.activity ?? null, minutes: payload.minutes ?? null,
      stage: 'DRAFT', confirmedAt: null };
    state.actions.push(action);
    await browser.storage.local.set({ [KEY]: state });
    return action.id;
  }).then(id => {
    void flushProgressActions().catch(error => {
      console.warn(`[ClemActions] stage=flush type=${error instanceof Error ? error.name : 'Unknown'}`);
    });
    return id;
  });
}

export function flushProgressActions(): Promise<void> {
  return serialize(async () => {
    const { session, confirmation } = await authState();
    if (session && !confirmation) await flushInside(session.user.id);
  });
}

async function flushInside(accountId: string): Promise<void> {
  const state = await saved(accountId);
  for (const action of state.actions.filter(row => row.stage === 'DRAFT')) {
    try {
      await enqueueForAndroid({ version: 1, type: 'PROGRESS_ACTION', id: action.id,
        actionType: action.actionType, occurredAt: action.occurredAt,
        ...(action.actionType === 'HABIT_SWAP' ? { activity: action.activity, minutes: action.minutes } : {}) });
    } catch (error) {
      console.warn(`[ClemActions] stage=encrypt-queue type=${error instanceof Error ? error.name : 'Unknown'}`);
      return;
    }
    const latest = await saved(accountId);
    await browser.storage.local.set({ [KEY]: { accountId, actions: latest.actions.map(row =>
      row.id === action.id ? { ...row, stage: 'AWAITING_PHONE' } : row) } });
  }
}

export function confirmProgressAction(accountId: string, actionId: string, confirmedAt: string): Promise<void> {
  return serialize(async () => {
    const state = await saved(accountId);
    if (!state.actions.some(row => row.id === actionId)) return;
    await browser.storage.local.set({ [KEY]: { accountId, actions: current(state.actions.map(row =>
      row.id === actionId ? { ...row, stage: 'CONFIRMED', confirmedAt } : row)) } });
  });
}
