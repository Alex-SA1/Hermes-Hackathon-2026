import { authState } from '../auth';
import { enqueueForAndroid } from '../relay';
import { makeReflectionWrite, type ReflectionWrite } from './contract';

export const REFLECTION_QUEUE = 'clemReflectionQueue';
export const REFLECTION_CACHE = 'clemReflectionCache';
type Pending = { payload: ReflectionWrite; stage: 'DRAFT' | 'AWAITING_PHONE' | 'CONFIRMED'; confirmedAt: string | null };
type Saved = { accountId: string; items: Pending[] };
let work: Promise<unknown> = Promise.resolve();
function serialize<T>(task: () => Promise<T>): Promise<T> {
  const next = work.then(task, task);
  work = next.catch(() => undefined);
  return next;
}
async function saved(accountId: string): Promise<Saved> {
  const value: unknown = (await browser.storage.local.get(REFLECTION_QUEUE))[REFLECTION_QUEUE];
  if (!value || typeof value !== 'object' || Array.isArray(value)) return { accountId, items: [] };
  const row = value as Record<string, unknown>;
  if (row.accountId !== accountId || !Array.isArray(row.items)) return { accountId, items: [] };
  return { accountId, items: row.items.filter(value => {
    try {
      if (!value || typeof value !== 'object' || Array.isArray(value)) return false;
      const item = value as Pending;
      const payload = makeReflectionWrite(item.payload, item.payload?.id, item.payload?.occurredAt);
      return JSON.stringify(payload) === JSON.stringify(item.payload)
        && ['DRAFT', 'AWAITING_PHONE', 'CONFIRMED'].includes(item.stage)
        && (item.stage !== 'CONFIRMED' || typeof item.confirmedAt === 'string');
    } catch { return false; }
  }) as Pending[] };
}
export async function visibleReflections(accountId: string): Promise<Pending[]> {
  return (await saved(accountId)).items.slice(-12).reverse();
}
export async function reflectionStage(accountId: string, id: string): Promise<Pending['stage'] | null> {
  return (await saved(accountId)).items.find(item => item.payload.id === id)?.stage ?? null;
}
export function createReflection(input: unknown, stableId: string = crypto.randomUUID(),
    occurredAt = new Date().toISOString()): Promise<string> {
  return serialize(async () => {
    const payload = makeReflectionWrite(input, stableId, occurredAt);
    const { session, confirmation } = await authState();
    if (!session || confirmation) throw new Error('Finish connecting this browser first');
    const state = await saved(session.user.id);
    if (state.items.some(item => item.payload.id === stableId)) return stableId;
    if (state.items.filter(item => item.stage !== 'CONFIRMED').length >= 100)
      throw new Error('Too many reflections are waiting for your phone');
    state.items = state.items.filter(item => item.stage !== 'CONFIRMED').slice(-100);
    state.items.push({ payload, stage: 'DRAFT', confirmedAt: null });
    await browser.storage.local.set({ [REFLECTION_QUEUE]: state });
    return payload.id;
  }).then(id => {
    void flushReflections().catch(error => console.warn(`[ClemReflection] stage=flush type=${error instanceof Error ? error.name : 'Unknown'}`));
    return id;
  });
}
export function flushReflections(): Promise<void> {
  return serialize(async () => {
    const { session, confirmation } = await authState();
    if (!session || confirmation) return;
    const state = await saved(session.user.id);
    for (const item of state.items.filter(item => item.stage === 'DRAFT')) {
      try { await enqueueForAndroid(item.payload); }
      catch (error) {
        console.warn(`[ClemReflection] stage=encrypt-queue type=${error instanceof Error ? error.name : 'Unknown'}`);
        return;
      }
      const latest = await saved(session.user.id);
      await browser.storage.local.set({ [REFLECTION_QUEUE]: { accountId: session.user.id,
        items: latest.items.map(row => row.payload.id === item.payload.id
          ? { ...row, stage: 'AWAITING_PHONE' } : row) } });
    }
  });
}
export function confirmReflection(accountId: string, id: string, appliedAt: string): Promise<void> {
  return serialize(async () => {
    const state = await saved(accountId);
    await browser.storage.local.set({ [REFLECTION_QUEUE]: { accountId,
      items: state.items.map(item => item.payload.id === id
        ? { ...item, stage: 'CONFIRMED', confirmedAt: appliedAt } : item) } });
  });
}
