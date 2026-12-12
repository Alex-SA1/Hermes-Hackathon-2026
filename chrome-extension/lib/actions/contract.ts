export type ProgressActionKind = 'URGE_RESISTED' | 'HABIT_SWAP';

export type ProgressActionPayload = {
  version: 1;
  type: 'PROGRESS_ACTION';
  id: string;
  actionType: ProgressActionKind;
  occurredAt: string;
  activity?: string;
  minutes?: number;
};

export function makeProgressAction(input: unknown, id: string, occurredAt: string): ProgressActionPayload {
  if (!input || typeof input !== 'object' || Array.isArray(input)) throw new Error('Invalid action');
  const body = input as Record<string, unknown>;
  if (body.actionType === 'URGE_RESISTED') {
    return { version: 1, type: 'PROGRESS_ACTION', id, actionType: 'URGE_RESISTED', occurredAt };
  }
  if (body.actionType === 'HABIT_SWAP') {
    const activity = typeof body.activity === 'string' ? body.activity.trim() : '';
    const minutes = body.minutes;
    if (!activity || activity.length > 120 || typeof minutes !== 'number'
        || !Number.isInteger(minutes) || minutes < 1 || minutes > 240)
      throw new Error('Enter an activity and a duration from 1 to 240 minutes');
    return { version: 1, type: 'PROGRESS_ACTION', id, actionType: 'HABIT_SWAP',
      occurredAt, activity, minutes };
  }
  throw new Error('Choose an action to log');
}

export function parseActionReceipt(value: unknown): { actionId: string; appliedAt: string } {
  if (!value || typeof value !== 'object' || Array.isArray(value)) throw new Error('Invalid action receipt');
  const row = value as Record<string, unknown>;
  const uuid = /^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$/i;
  if (row.version !== 1 || row.type !== 'ACTION_APPLIED' || typeof row.id !== 'string'
      || typeof row.actionId !== 'string' || row.id !== row.actionId || !uuid.test(row.actionId)
      || typeof row.appliedAt !== 'string'
      || !/^\d{4}-\d{2}-\d{2}T\d{2}:\d{2}:\d{2}(?:\.\d+)?Z$/.test(row.appliedAt)
      || Number.isNaN(Date.parse(row.appliedAt))) throw new Error('Invalid action receipt');
  return { actionId: row.actionId, appliedAt: row.appliedAt };
}
