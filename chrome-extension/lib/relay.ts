import { apiRequest, object, stringField, ApiError } from './api';
import { authState } from './auth';
import { encryptRelay } from './relay-crypto';

const KEY = 'clemRelayKey';
const OUTBOX = 'clemRelayOutbox';
const CONFIRMATION = 'clemRelayConfirmation';

type Pending = { id: string; recipientDeviceId: string; nonce: string; ciphertext: string };
let work: Promise<unknown> = Promise.resolve();

function serialize<T>(task: () => Promise<T>): Promise<T> {
  const next = work.then(task, task);
  work = next.catch(() => undefined);
  return next;
}

async function savedOutbox(): Promise<Pending[]> {
  const value: unknown = (await browser.storage.local.get(OUTBOX))[OUTBOX];
  if (!Array.isArray(value)) return [];
  return value.filter((row): row is Pending => typeof row === 'object' && row !== null
    && typeof row.id === 'string' && typeof row.recipientDeviceId === 'string'
    && typeof row.nonce === 'string' && typeof row.ciphertext === 'string');
}

/** Payloads contain their own type and stable domain ID; the relay sees neither. */
export function enqueueForAndroid(payload: unknown): Promise<number> {
  return serialize(async () => {
    const body = object(payload);
    if (body.version !== 1 || typeof body.type !== 'string' || !body.type || body.type.length > 64
        || typeof body.id !== 'string' || !body.id
        || new TextEncoder().encode(JSON.stringify(body)).length > 256_000)
      throw new Error('Invalid relay payload');
    const { session } = await authState();
    const saved = await browser.storage.local.get([KEY, CONFIRMATION]);
    const key: unknown = saved[KEY];
    if (!session || typeof key !== 'string') throw new Error('Approve this browser on Android first');
    if (saved[CONFIRMATION]) throw new Error('Confirm the phone key fingerprint before syncing');
    const response = object(await apiRequest('/api/v1/devices', 'GET', undefined, session.accessToken));
    const devices: unknown = response.devices;
    if (!Array.isArray(devices)) throw new Error('Invalid device list');
    const recipients = devices.map(object).filter(device => device.platform === 'ANDROID')
      .map(device => stringField(device, 'id'));
    if (recipients.length === 0) throw new Error('No Android device is connected');
    const pending = await savedOutbox();
    if (pending.length + recipients.length > 1_000) throw new Error('Encrypted outbox is full');
    for (const recipientDeviceId of recipients) {
      const id = crypto.randomUUID();
      const encrypted = await encryptRelay(key, id, session.deviceId, recipientDeviceId, payload);
      pending.push({ id, recipientDeviceId, ...encrypted });
    }
    await browser.storage.local.set({ [OUTBOX]: pending });
    // At this point the ciphertext is durable. A failed upload is retried by the background alarm.
    try { await flushInside(); } catch { /* Retry later. */ }
    return recipients.length;
  });
}

export function flushRelayOutbox(): Promise<void> { return serialize(flushInside); }

async function flushInside(): Promise<void> {
  const { session } = await authState();
  if (!session) return;
  if ((await browser.storage.local.get(CONFIRMATION))[CONFIRMATION]) return;
  const pending = await savedOutbox();
  for (const row of pending) {
    try {
      await apiRequest('/api/v1/relay/messages', 'POST', row, session.accessToken);
      const remaining = await savedOutbox();
      await browser.storage.local.set({ [OUTBOX]: remaining.filter(item => item.id !== row.id) });
    } catch (error) {
      if (error instanceof ApiError && error.status === 400) {
        const response = object(await apiRequest('/api/v1/devices', 'GET', undefined, session.accessToken));
        if (!Array.isArray(response.devices)) throw new Error('Invalid device list');
        const stillActive = response.devices.map(object).some(device => device.id === row.recipientDeviceId);
        if (!stillActive) {
          const remaining = await savedOutbox();
          await browser.storage.local.set({ [OUTBOX]: remaining.filter(item => item.id !== row.id) });
          continue; // The phone removed this recipient; do not retry an impossible route.
        }
      }
      throw error;
    }
  }
}
