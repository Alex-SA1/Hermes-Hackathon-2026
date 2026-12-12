import assert from 'node:assert/strict';
import { test } from 'node:test';
import { decode, encode, encryptRelay, makePairingKey, unwrapRelayKey } from '../lib/relay-crypto.ts';

test('phone-style ECDH handoff unwraps and relay AAD rejects changed routing', async () => {
  const pairingId = crypto.randomUUID();
  const browser = await makePairingKey();
  const phone = await crypto.subtle.generateKey({ name: 'ECDH', namedCurve: 'P-256' }, true, ['deriveBits']);
  const browserPublic = await crypto.subtle.importKey('spki', decode(browser.publicKey),
    { name: 'ECDH', namedCurve: 'P-256' }, false, []);
  const shared = await crypto.subtle.deriveBits({ name: 'ECDH', public: browserPublic }, phone.privateKey, 256);
  const input = await crypto.subtle.importKey('raw', shared, 'HKDF', false, ['deriveKey']);
  const wrappingKey = await crypto.subtle.deriveKey({ name: 'HKDF', hash: 'SHA-256',
    salt: new TextEncoder().encode(pairingId), info: new TextEncoder().encode('clem-pairing-v1') },
  input, { name: 'AES-GCM', length: 256 }, false, ['encrypt']);
  const raw = crypto.getRandomValues(new Uint8Array(32));
  const nonce = crypto.getRandomValues(new Uint8Array(12));
  const wrapped = await crypto.subtle.encrypt({ name: 'AES-GCM', iv: nonce,
    additionalData: new TextEncoder().encode(pairingId) }, wrappingKey, raw);
  const envelope = JSON.stringify({ version: 1,
    phonePublicKey: encode(await crypto.subtle.exportKey('spki', phone.publicKey)),
    nonce: encode(nonce), ciphertext: encode(wrapped) });
  const { relayKey: key, phoneKeyFingerprint } = await unwrapRelayKey(pairingId, browser.privateKey, envelope);
  assert.equal(key, encode(raw));
  assert.equal(phoneKeyFingerprint.length, 12);
  await assert.rejects(unwrapRelayKey(crypto.randomUUID(), browser.privateKey, envelope));

  const id = crypto.randomUUID();
  const sender = crypto.randomUUID();
  const recipient = crypto.randomUUID();
  const payload = { version: 1, type: 'test', id: crypto.randomUUID() };
  const encrypted = await encryptRelay(key, id, sender, recipient, payload);
  const contentKey = await crypto.subtle.importKey('raw', decode(key), 'AES-GCM', false, ['decrypt']);
  const readable = await crypto.subtle.decrypt({ name: 'AES-GCM', iv: decode(encrypted.nonce),
    additionalData: new TextEncoder().encode(`${id}:${sender}:${recipient}`) },
  contentKey, decode(encrypted.ciphertext));
  assert.deepEqual(JSON.parse(new TextDecoder().decode(readable)), payload);
  await assert.rejects(crypto.subtle.decrypt({ name: 'AES-GCM', iv: decode(encrypted.nonce),
    additionalData: new TextEncoder().encode(`${id}:${sender}:${crypto.randomUUID()}`) },
  contentKey, decode(encrypted.ciphertext)));
});
