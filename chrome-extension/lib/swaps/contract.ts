export type QuickSwap = { code: string; label: string; completions: number };
export type TimedSwap = { id: string; activity: string; minutes: number; occurredAt: string };
export type SwapsSnapshot = { generatedAt: string; ideas: QuickSwap[]; suggestedCode: string | null;
  history: TimedSwap[]; historyTotal: number; goalActivity: string | null; goalSessionMinutes: number | null };
export type SwapsCache = SwapsSnapshot & { accountId: string; senderDeviceId: string;
  sequence: number; receivedAt: string };

const uuid = /^[0-9a-f]{8}-(?:[0-9a-f]{4}-){3}[0-9a-f]{12}$/i;
const instant = /^\d{4}-\d{2}-\d{2}T\d{2}:\d{2}:\d{2}(?:\.\d+)?Z$/;
function record(value: unknown): Record<string, unknown> {
  if (!value || typeof value !== 'object' || Array.isArray(value)) throw new Error('Invalid swaps data');
  return value as Record<string, unknown>;
}
function time(value: unknown): string {
  if (typeof value !== 'string' || !instant.test(value) || Number.isNaN(Date.parse(value)))
    throw new Error('Invalid swaps time');
  return value;
}
function count(value: unknown, max = 1_000_000): number {
  if (typeof value !== 'number' || !Number.isSafeInteger(value) || value < 0 || value > max)
    throw new Error('Invalid swaps count');
  return value;
}
export function parseSwapsSnapshot(value: unknown): SwapsSnapshot {
  const message = record(value);
  if (message.version !== 1 || message.type !== 'SWAPS_SNAPSHOT' || typeof message.id !== 'string'
      || !uuid.test(message.id)) throw new Error('Invalid swaps snapshot');
  const generatedAt = time(message.generatedAt);
  const snapshot = record(message.snapshot);
  if (!Array.isArray(snapshot.ideas) || snapshot.ideas.length > 20 || !Array.isArray(snapshot.history)
      || snapshot.history.length > 30) throw new Error('Invalid swaps lists');
  const seenCodes = new Set<string>();
  const ideas: QuickSwap[] = snapshot.ideas.map(value => {
    const row = record(value);
    if (typeof row.code !== 'string' || !/^[A-Z_]{1,40}$/.test(row.code) || seenCodes.has(row.code)
        || typeof row.label !== 'string' || !row.label.trim() || row.label.length > 100)
      throw new Error('Invalid swap idea');
    seenCodes.add(row.code);
    return { code: row.code, label: row.label, completions: count(row.completions) };
  });
  const suggestedCode = snapshot.suggestedCode;
  const best = ideas.filter(row => row.completions > 0)
    .reduce<QuickSwap | null>((winner, row) => !winner || row.completions > winner.completions ? row : winner, null);
  if (suggestedCode !== (best?.code ?? null)) throw new Error('Invalid swap suggestion');
  const seenIds = new Set<string>();
  const history: TimedSwap[] = snapshot.history.map(value => {
    const row = record(value);
    if (typeof row.id !== 'string' || !uuid.test(row.id) || seenIds.has(row.id)
        || typeof row.activity !== 'string' || !row.activity.trim() || row.activity.length > 240)
      throw new Error('Invalid timed swap');
    seenIds.add(row.id);
    const minutes = count(row.minutes, 10_080);
    if (minutes < 1) throw new Error('Invalid timed swap duration');
    return { id: row.id, activity: row.activity, minutes, occurredAt: time(row.occurredAt) };
  });
  const historyTotal = count(snapshot.historyTotal);
  if (historyTotal < history.length) throw new Error('Invalid swap history total');
  const goalActivity = snapshot.goalActivity;
  const goalSessionMinutes = snapshot.goalSessionMinutes;
  if ((goalActivity === null) !== (goalSessionMinutes === null)
      || (goalActivity !== null && (typeof goalActivity !== 'string' || !goalActivity.trim()
        || goalActivity.length > 240 || count(goalSessionMinutes, 10_080) < 1)))
    throw new Error('Invalid swap goal');
  return { generatedAt, ideas, suggestedCode: suggestedCode as string | null,
    history, historyTotal, goalActivity: goalActivity as string | null,
    goalSessionMinutes: goalSessionMinutes as number | null };
}

export function parseSwapsCache(value: unknown, accountId: string): SwapsCache | null {
  try {
    const row = record(value);
    if (row.accountId !== accountId || typeof row.senderDeviceId !== 'string' || !uuid.test(row.senderDeviceId)
        || typeof row.sequence !== 'number' || !Number.isSafeInteger(row.sequence) || row.sequence < 1)
      return null;
    const parsed = parseSwapsSnapshot({ version: 1, type: 'SWAPS_SNAPSHOT',
      id: '00000000-0000-0000-0000-000000000000', generatedAt: row.generatedAt,
      snapshot: { ideas: row.ideas, suggestedCode: row.suggestedCode, history: row.history,
        historyTotal: row.historyTotal, goalActivity: row.goalActivity,
        goalSessionMinutes: row.goalSessionMinutes } });
    return { accountId, senderDeviceId: row.senderDeviceId, sequence: row.sequence,
      receivedAt: time(row.receivedAt), ...parsed };
  } catch { return null; }
}
