import { apiRequest, object, stringField } from './api';

const SESSION_KEY = 'clemSession';
const PAIRING_KEY = 'clemPairing';
const INSTALLATION_KEY = 'clemInstallationId';

export type Pairing = {
  pairingId: string;
  requestToken: string;
  verificationCode: string;
  expiresAt: string;
};

export type Session = {
  accessToken: string;
  deviceId: string;
  user: { id: string; displayName: string };
};

export type AuthState = { pairing: Pairing | null; session: Session | null };

function parsePairing(value: unknown): Pairing {
  const row = object(value);
  return {
    pairingId: stringField(row, 'pairingId'),
    requestToken: stringField(row, 'requestToken'),
    verificationCode: stringField(row, 'verificationCode'),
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
  const saved = await browser.storage.local.get([SESSION_KEY, PAIRING_KEY]);
  return {
    pairing: saved[PAIRING_KEY] ? parsePairing(saved[PAIRING_KEY]) : null,
    session: saved[SESSION_KEY] ? parseSession(saved[SESSION_KEY]) : null,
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
  const result = await browser.identity.getAuthToken({ interactive: true });
  const googleAccessToken = typeof result === 'string' ? result : result.token;
  if (!googleAccessToken) throw new Error('Google did not provide an access token');
  const response = await apiRequest('/api/v1/auth/chrome/pairings', 'POST', {
    googleAccessToken,
    installationId: await installationId(),
    displayName: 'Chrome extension',
  });
  const pairing = parsePairing(response);
  await browser.storage.local.set({ [PAIRING_KEY]: pairing });
  return pairing;
}

export async function checkPairing(pairing: Pairing): Promise<AuthState> {
  if (Date.now() >= Date.parse(pairing.expiresAt)) throw new Error('Pairing expired. Start again.');
  const response = object(await apiRequest(`/api/v1/auth/chrome/pairings/${pairing.pairingId}/complete`,
    'POST', { requestToken: pairing.requestToken }));
  if (response.status === 'PENDING') return { pairing, session: null };
  if (response.status !== 'ACTIVE') throw new Error('Invalid pairing response');
  const session = parseSession(response.session);
  await browser.storage.local.set({ [SESSION_KEY]: session });
  await browser.storage.local.remove(PAIRING_KEY);
  return { pairing: null, session };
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
      return false;
    }
    return true; // Offline: keep the local device session and retry later.
  }
}

export async function signOut(session: Session): Promise<void> {
  await apiRequest('/api/v1/auth/sessions/current', 'DELETE', undefined, session.accessToken);
  await browser.storage.local.remove(SESSION_KEY);
  await browser.identity.clearAllCachedAuthTokens();
}
