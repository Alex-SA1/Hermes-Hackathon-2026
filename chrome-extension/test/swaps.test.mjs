import assert from 'node:assert/strict';
import { test } from 'node:test';
import { parseSwapsCache, parseSwapsSnapshot } from '../lib/swaps/contract.ts';
import { decryptRelay, encode, encryptRelay } from '../lib/relay-crypto.ts';

const snapshot = { version: 1, type: 'SWAPS_SNAPSHOT', id: crypto.randomUUID(),
  generatedAt: '2026-12-12T12:00:00Z', snapshot: {
    ideas: [{ code: 'STRETCH', label: 'Stretch', completions: 1 },
      { code: 'WATER', label: 'Drink water', completions: 3 },
      { code: 'WALK', label: 'Take a short walk', completions: 0 }],
    suggestedCode: 'WATER', history: [{ id: crypto.randomUUID(), activity: 'Guitar practice',
      minutes: 25, occurredAt: '2026-12-12T11:00:00Z' }], historyTotal: 1,
    goalActivity: 'guitar', goalSessionMinutes: 20 } };

test('phone swap summary is encrypted, validated, and scoped to the signed-in account', async () => {
  const parsed = parseSwapsSnapshot(snapshot);
  assert.equal(parsed.suggestedCode, 'WATER');
  assert.equal(parsed.history[0].activity, 'Guitar practice');
  const key = encode(crypto.getRandomValues(new Uint8Array(32)));
  const envelopeId = crypto.randomUUID();
  const sender = crypto.randomUUID();
  const recipient = crypto.randomUUID();
  const encrypted = await encryptRelay(key, envelopeId, sender, recipient, snapshot);
  assert.deepEqual(await decryptRelay(key, envelopeId, sender, recipient,
    encrypted.nonce, encrypted.ciphertext), snapshot);
  const cache = { accountId: 'owner', senderDeviceId: sender, sequence: 10,
    receivedAt: '2026-12-12T12:01:00Z', ...parsed };
  assert.equal(parseSwapsCache(cache, 'owner')?.history.length, 1);
  assert.equal(parseSwapsCache(cache, 'other'), null);
});

test('inconsistent recommendations and malformed timed history are rejected', () => {
  assert.throws(() => parseSwapsSnapshot({ ...snapshot, snapshot: { ...snapshot.snapshot,
    suggestedCode: 'STRETCH' } }));
  assert.throws(() => parseSwapsSnapshot({ ...snapshot, snapshot: { ...snapshot.snapshot,
    history: [{ ...snapshot.snapshot.history[0], activity: '' }] } }));
  assert.throws(() => parseSwapsSnapshot({ ...snapshot, snapshot: { ...snapshot.snapshot,
    historyTotal: 0 } }));
});
