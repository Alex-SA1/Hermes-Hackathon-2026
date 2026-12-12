const encoder = new TextEncoder();

export function encode(bytes: ArrayBuffer | Uint8Array): string {
  const data = bytes instanceof Uint8Array ? bytes : new Uint8Array(bytes);
  return btoa(String.fromCharCode(...data)).replaceAll('+', '-').replaceAll('/', '_').replaceAll('=', '');
}

export function decode(value: string): ArrayBuffer {
  if (!/^[A-Za-z0-9_-]+$/.test(value)) throw new Error('Invalid encrypted data');
  const binary = atob(value.replaceAll('-', '+').replaceAll('_', '/') + '='.repeat((4 - value.length % 4) % 4));
  const bytes = new Uint8Array(new ArrayBuffer(binary.length));
  for (let index = 0; index < binary.length; index += 1) bytes[index] = binary.charCodeAt(index);
  return bytes.buffer;
}

export async function makePairingKey(): Promise<{ publicKey: string; privateKey: JsonWebKey; fingerprint: string }> {
  const pair = await crypto.subtle.generateKey({ name: 'ECDH', namedCurve: 'P-256' }, true, ['deriveBits']);
  const publicBytes = await crypto.subtle.exportKey('spki', pair.publicKey);
  return {
    publicKey: encode(publicBytes),
    privateKey: await crypto.subtle.exportKey('jwk', pair.privateKey),
    fingerprint: await keyFingerprint(encode(publicBytes)),
  };
}

export async function keyFingerprint(publicKey: string): Promise<string> {
  const hash = new Uint8Array(await crypto.subtle.digest('SHA-256', decode(publicKey)));
  return [...hash.slice(0, 6)].map(byte => byte.toString(16).padStart(2, '0')).join('');
}

export async function unwrapRelayKey(pairingId: string, privateJwk: JsonWebKey,
    envelopeText: string): Promise<{ relayKey: string; phoneKeyFingerprint: string }> {
  const envelope: unknown = JSON.parse(envelopeText);
  if (typeof envelope !== 'object' || envelope === null || Array.isArray(envelope)) throw new Error('Invalid key handoff');
  const row = envelope as Record<string, unknown>;
  if (row.version !== 1 || typeof row.phonePublicKey !== 'string' || typeof row.nonce !== 'string'
      || typeof row.ciphertext !== 'string') throw new Error('Invalid key handoff');
  const privateKey = await crypto.subtle.importKey('jwk', privateJwk, { name: 'ECDH', namedCurve: 'P-256' }, false, ['deriveBits']);
  const phoneKey = await crypto.subtle.importKey('spki', decode(row.phonePublicKey),
    { name: 'ECDH', namedCurve: 'P-256' }, false, []);
  const shared = await crypto.subtle.deriveBits({ name: 'ECDH', public: phoneKey }, privateKey, 256);
  const input = await crypto.subtle.importKey('raw', shared, 'HKDF', false, ['deriveKey']);
  const wrapKey = await crypto.subtle.deriveKey({ name: 'HKDF', hash: 'SHA-256',
    salt: encoder.encode(pairingId), info: encoder.encode('clem-pairing-v1') }, input,
  { name: 'AES-GCM', length: 256 }, false, ['decrypt']);
  const raw = await crypto.subtle.decrypt({ name: 'AES-GCM', iv: decode(row.nonce),
    additionalData: encoder.encode(pairingId) }, wrapKey, decode(row.ciphertext));
  if (raw.byteLength !== 32) throw new Error('Invalid key handoff');
  return { relayKey: encode(raw), phoneKeyFingerprint: await keyFingerprint(row.phonePublicKey) };
}

export async function encryptRelay(keyText: string, id: string, senderId: string,
    recipientId: string, plaintext: unknown): Promise<{ nonce: string; ciphertext: string }> {
  const key = await crypto.subtle.importKey('raw', decode(keyText), 'AES-GCM', false, ['encrypt']);
  const nonce = crypto.getRandomValues(new Uint8Array(12));
  const ciphertext = await crypto.subtle.encrypt({ name: 'AES-GCM', iv: nonce,
    additionalData: encoder.encode(`${id}:${senderId}:${recipientId}`) }, key,
  encoder.encode(JSON.stringify(plaintext)));
  return { nonce: encode(nonce), ciphertext: encode(ciphertext) };
}

export async function decryptRelay(keyText: string, id: string, senderId: string,
    recipientId: string, nonceText: string, ciphertextText: string): Promise<unknown> {
  const key = await crypto.subtle.importKey('raw', decode(keyText), 'AES-GCM', false, ['decrypt']);
  const plaintext = await crypto.subtle.decrypt({ name: 'AES-GCM', iv: decode(nonceText),
    additionalData: encoder.encode(`${id}:${senderId}:${recipientId}`) }, key, decode(ciphertextText));
  return JSON.parse(new TextDecoder('utf-8', { fatal: true }).decode(plaintext)) as unknown;
}
