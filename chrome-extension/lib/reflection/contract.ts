export type ReflectionWrite =
  | { version: 1; type: 'REFLECTION_WRITE'; id: string; recordType: 'CHECK_IN'; occurredAt: string;
      contextCode: string; moodCode: string }
  | { version: 1; type: 'REFLECTION_WRITE'; id: string; recordType: 'JOURNAL'; occurredAt: string;
      entryDate: string; body: string; isPrivate: boolean }
  | { version: 1; type: 'REFLECTION_WRITE'; id: string; recordType: 'NUDGE_RESPONSE'; occurredAt: string;
      patternEventId: string; site: string; choice: 'CONTINUE' | 'TAKE_BREAK' };

const uuid = /^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$/i;
const contexts = ['ALONE', 'FRIENDS', 'WORK', 'HOBBY'];
const moods = ['AWFUL', 'MEH', 'OKAY', 'GOOD'];
const date = /^\d{4}-\d{2}-\d{2}$/;
const validDate = (value: string): boolean => date.test(value)
  && !Number.isNaN(Date.parse(`${value}T00:00:00Z`))
  && new Date(`${value}T00:00:00Z`).toISOString().slice(0, 10) === value;
const time = (value: unknown): value is string => typeof value === 'string' && !Number.isNaN(Date.parse(value));

export function makeReflectionWrite(input: unknown, id: string, occurredAt: string): ReflectionWrite {
  if (!input || typeof input !== 'object' || Array.isArray(input) || !uuid.test(id)) throw new Error('Invalid reflection');
  const row = input as Record<string, unknown>;
  if (row.recordType === 'CHECK_IN' && contexts.includes(String(row.contextCode))
      && moods.includes(String(row.moodCode))) {
    return { version: 1, type: 'REFLECTION_WRITE', id, recordType: 'CHECK_IN', occurredAt,
      contextCode: String(row.contextCode), moodCode: String(row.moodCode) };
  }
  if (row.recordType === 'JOURNAL' && typeof row.body === 'string'
      && row.body.trim().length > 0 && row.body.trim().length <= 8_000
      && typeof row.entryDate === 'string' && validDate(row.entryDate)
      && row.entryDate >= '2000-01-01'
      && Date.parse(`${row.entryDate}T00:00:00Z`) <= Date.now() + 2 * 24 * 60 * 60 * 1000
      && typeof row.isPrivate === 'boolean') {
    return { version: 1, type: 'REFLECTION_WRITE', id, recordType: 'JOURNAL', occurredAt,
      entryDate: row.entryDate, body: row.body.trim(), isPrivate: row.isPrivate };
  }
  if (row.recordType === 'NUDGE_RESPONSE' && typeof row.patternEventId === 'string'
      && uuid.test(row.patternEventId) && typeof row.site === 'string'
      && /^[a-z0-9.-]{1,253}$/.test(row.site) && row.site.includes('.')
      && !row.site.includes('..') && !row.site.startsWith('.') && !row.site.endsWith('.')
      && (row.choice === 'CONTINUE' || row.choice === 'TAKE_BREAK')) {
    return { version: 1, type: 'REFLECTION_WRITE', id, recordType: 'NUDGE_RESPONSE', occurredAt,
      patternEventId: row.patternEventId, site: row.site, choice: row.choice };
  }
  throw new Error('Complete the reflection before saving');
}

export type ReflectionSnapshot = { generatedAt: string; entries: Array<{ id: string; entryDate: string;
  body: string; truncated: boolean; isPrivate: boolean; updatedAt: string }>;
  checkIns: Array<{ id: string; occurredAt: string; contextCode: string | null; moodCode: string | null }> };
export type ReflectionCache = ReflectionSnapshot & { accountId: string; receivedAt: string };

export function parseReflectionSnapshot(value: unknown): ReflectionSnapshot {
  if (!value || typeof value !== 'object' || Array.isArray(value)) throw new Error('Invalid reflection snapshot');
  const row = value as Record<string, unknown>;
  if (row.version !== 1 || row.type !== 'REFLECTION_SNAPSHOT' || !time(row.generatedAt)
      || !row.snapshot || typeof row.snapshot !== 'object' || Array.isArray(row.snapshot)) throw new Error('Invalid reflection snapshot');
  const data = row.snapshot as Record<string, unknown>;
  if (!Array.isArray(data.entries) || data.entries.length > 10 || !Array.isArray(data.checkIns)
      || data.checkIns.length > 20) throw new Error('Invalid reflection history');
  const entries = data.entries.map(value => {
    if (!value || typeof value !== 'object' || Array.isArray(value)) throw new Error('Invalid journal entry');
    const item = value as Record<string, unknown>;
    if (typeof item.id !== 'string' || !uuid.test(item.id) || typeof item.entryDate !== 'string'
        || !validDate(item.entryDate) || typeof item.body !== 'string' || item.body.length > 8_000
        || typeof item.truncated !== 'boolean' || typeof item.isPrivate !== 'boolean'
        || !time(item.updatedAt)) throw new Error('Invalid journal entry');
    return { id: item.id, entryDate: item.entryDate, body: item.body, truncated: item.truncated,
      isPrivate: item.isPrivate, updatedAt: item.updatedAt };
  });
  const checkIns = data.checkIns.map(value => {
    if (!value || typeof value !== 'object' || Array.isArray(value)) throw new Error('Invalid check-in');
    const item = value as Record<string, unknown>;
    if (typeof item.id !== 'string' || !uuid.test(item.id) || !time(item.occurredAt)
        || (item.contextCode !== null && !contexts.includes(String(item.contextCode)))
        || (item.moodCode !== null && !moods.includes(String(item.moodCode)))) throw new Error('Invalid check-in');
    return { id: item.id, occurredAt: item.occurredAt, contextCode: item.contextCode as string | null,
      moodCode: item.moodCode as string | null };
  });
  return { generatedAt: row.generatedAt, entries, checkIns };
}

export function parseReflectionReceipt(value: unknown): { id: string; appliedAt: string } {
  if (!value || typeof value !== 'object' || Array.isArray(value)) throw new Error('Invalid receipt');
  const row = value as Record<string, unknown>;
  if (row.version !== 1 || row.type !== 'REFLECTION_APPLIED' || typeof row.id !== 'string'
      || !uuid.test(row.id) || !time(row.appliedAt)) throw new Error('Invalid receipt');
  return { id: row.id, appliedAt: row.appliedAt };
}
