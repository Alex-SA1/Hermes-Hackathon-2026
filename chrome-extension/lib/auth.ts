import { apiRequest, object, stringField } from './api';
import { makePairingKey, unwrapRelayKey } from './relay-crypto';

const SESSION_KEY = 'clemSession';
const PAIRING_KEY = 'clemPairing';
const INSTALLATION_KEY = 'clemInstallationId';
const RELAY_KEY = 'clemRelayKey';
const CONFIRMATION_KEY = 'clemRelayConfirmation';
const RECEIVED_KEYS = ['clemRelayInbox', 'clemRelayCursor', 'clemDashboardSummary'];
const ACTION_KEY = 'clemProgressActions';
const REFLECTION_KEYS = ['clemReflectionQueue', 'clemReflectionCache'];
const SETTINGS_KEY = 'clemSettingsCache';
const NUDGE_KEY = 'clemNudgeState';
const SWAPS_KEY = 'clemSwapsCache';

async function clearNudgeNotifications(): Promise<void> {
  const active = await browser.notifications.getAll();
  await Promise.all(Object.keys(active).filter(id => id.startsWith('clem-pause:'))
    .map(id => browser.notifications.clear(id)));
}

export type Pairing = {
  pairingId: string;
  requestToken: string;
  verificationCode: string;
  keyFingerprint: string;
  privateKeyJwk: JsonWebKey;
  expiresAt: string;
};

export type Session = {
  accessToken: string;
  deviceId: string;
  user: { id: string; displayName: string };
};

export type RelayConfirmation = { pairingId: string; phoneKeyFingerprint: string };
export type AuthState = { pairing: Pairing | null; session: Session | null; confirmation?: RelayConfirmation | null };

function parsePairing(value: unknown): Pairing {
  const row = object(value);
  return {
    pairingId: stringField(row, 'pairingId'),
    requestToken: stringField(row, 'requestToken'),
    verificationCode: stringField(row, 'verificationCode'),
    keyFingerprint: stringField(row, 'keyFingerprint'),
    privateKeyJwk: object(row.privateKeyJwk) as JsonWebKey,
    expiresAt: stringField(row, 'expiresAt'),
  };
}

function parseSession(value: unknown): Session {
  const row = object(value);
  const user = object(row.user);
  return {
    accessToken: stringField(row, 'accessToken'),
    deviceId: stringField(row, 'deviceId'),
    user: { id: stringField(user, 'id'), displayName: stringField(user, 'displayName') },
  };
}

export async function authState(): Promise<AuthState> {
  const saved = await browser.storage.local.get([SESSION_KEY, PAIRING_KEY, RELAY_KEY, CONFIRMATION_KEY]);
  if (saved[SESSION_KEY] && !saved[RELAY_KEY]) {
    await browser.storage.local.remove([SESSION_KEY, CONFIRMATION_KEY]); // Older installations must pair again for E2EE.
    await browser.storage.local.remove(['clemTrackingState', 'clemTrackingPending']);
    await browser.storage.local.remove(RECEIVED_KEYS);
    await browser.storage.local.remove(ACTION_KEY);
    await browser.storage.local.remove(REFLECTION_KEYS);
    await browser.storage.local.remove(SETTINGS_KEY);
    await browser.storage.local.remove(NUDGE_KEY);
    await browser.storage.local.remove(SWAPS_KEY);
    await clearNudgeNotifications().catch(() => undefined);
    saved[SESSION_KEY] = null;
  }
  const confirmation = saved[CONFIRMATION_KEY] ? object(saved[CONFIRMATION_KEY]) : null;
  return {
    pairing: saved[PAIRING_KEY] ? parsePairing(saved[PAIRING_KEY]) : null,
    session: saved[SESSION_KEY] ? parseSession(saved[SESSION_KEY]) : null,
    confirmation: confirmation ? {
      pairingId: stringField(confirmation, 'pairingId'),
      phoneKeyFingerprint: stringField(confirmation, 'phoneKeyFingerprint'),
    } : null,
  };
}

async function installationId(): Promise<string> {
  const saved = await browser.storage.local.get(INSTALLATION_KEY);
  if (typeof saved[INSTALLATION_KEY] === 'string') return saved[INSTALLATION_KEY];
  const id = crypto.randomUUID();
  await browser.storage.local.set({ [INSTALLATION_KEY]: id });
  return id;
}

export async function startPairing(): Promise<Pairing> {
  const pairingKey = await makePairingKey();
  const result = await browser.identity.getAuthToken({ interactive: true });
  const googleAccessToken = typeof result === 'string' ? result : result.token;
  if (!googleAccessToken) throw new Error('Google did not provide an access token');
  const response = await apiRequest('/api/v1/auth/chrome/pairings', 'POST', {
    googleAccessToken,
    installationId: await installationId(),
    displayName: 'Chrome extension',
    browserPublicKey: pairingKey.publicKey,
  });
  const pairing = parsePairing({ ...object(response), privateKeyJwk: pairingKey.privateKey });
  if (pairing.keyFingerprint !== pairingKey.fingerprint) throw new Error('Pairing key fingerprint mismatch');
  await browser.storage.local.set({ [PAIRING_KEY]: pairing });
  return pairing;
}

export async function checkPairing(pairing: Pairing): Promise<AuthState> {
  if (Date.now() >= Date.parse(pairing.expiresAt)) throw new Error('Pairing expired. Start again.');
  const response = object(await apiRequest(`/api/v1/auth/chrome/pairings/${pairing.pairingId}/complete`,
    'POST', { requestToken: pairing.requestToken }));
  if (response.status === 'PENDING') return { pairing, session: null };
  if (response.status !== 'ACTIVE') throw new Error('Invalid pairing response');
  const { relayKey, phoneKeyFingerprint } = await unwrapRelayKey(pairing.pairingId, pairing.privateKeyJwk,
    stringField(response, 'keyEnvelope'));
  const session = parseSession(response.session);
  const confirmation = { pairingId: pairing.pairingId, phoneKeyFingerprint };
  await browser.storage.local.set({ [SESSION_KEY]: session, [RELAY_KEY]: relayKey,
    [CONFIRMATION_KEY]: confirmation });
  await browser.storage.local.remove(PAIRING_KEY);
  return { pairing: null, session, confirmation };
}

export async function confirmRelayKey(): Promise<void> {
  await browser.storage.local.remove(CONFIRMATION_KEY);
}

export async function discardPairing(): Promise<void> {
  await browser.storage.local.remove(PAIRING_KEY);
}

export async function verifySession(session: Session): Promise<boolean> {
  try {
    await apiRequest('/api/v1/users/me', 'GET', undefined, session.accessToken);
    return true;
  } catch (error) {
    if (error instanceof Error && 'status' in error && error.status === 401) {
      await browser.storage.local.remove(SESSION_KEY);
      await browser.storage.local.remove(RELAY_KEY);
      await browser.storage.local.remove(CONFIRMATION_KEY);
      await browser.storage.local.remove('clemRelayOutbox');
      await browser.storage.local.remove(['clemTrackingState', 'clemTrackingPending']);
      await browser.storage.local.remove(RECEIVED_KEYS);
      await browser.storage.local.remove(ACTION_KEY);
      await browser.storage.local.remove(REFLECTION_KEYS);
      await browser.storage.local.remove(SETTINGS_KEY);
      await browser.storage.local.remove(NUDGE_KEY);
      await browser.storage.local.remove(SWAPS_KEY);
      await clearNudgeNotifications().catch(() => undefined);
      return false;
    }
    return true; // Offline: keep the local device session and retry later.
  }
}

export async function signOut(session: Session): Promise<void> {
  await apiRequest('/api/v1/auth/sessions/current', 'DELETE', undefined, session.accessToken);
  await browser.storage.local.remove(SESSION_KEY);
  await browser.storage.local.remove(RELAY_KEY);
  await browser.storage.local.remove(CONFIRMATION_KEY);
  await browser.storage.local.remove('clemRelayOutbox');
  await browser.storage.local.remove(['clemTrackingState', 'clemTrackingPending']);
  await browser.storage.local.remove(RECEIVED_KEYS);
  await browser.storage.local.remove(ACTION_KEY);
  await browser.storage.local.remove(REFLECTION_KEYS);
  await browser.storage.local.remove(SETTINGS_KEY);
  await browser.storage.local.remove(NUDGE_KEY);
  await browser.storage.local.remove(SWAPS_KEY);
  await clearNudgeNotifications().catch(() => undefined);
  await browser.identity.clearAllCachedAuthTokens();
}
