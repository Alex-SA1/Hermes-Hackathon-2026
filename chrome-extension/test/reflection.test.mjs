import assert from 'node:assert/strict';
import { test } from 'node:test';
import { makeReflectionWrite, parseReflectionReceipt, parseReflectionSnapshot } from '../lib/reflection/contract.ts';
import { decryptRelay, encode, encryptRelay } from '../lib/relay-crypto.ts';

test('check-in and journal writes are bounded, stable, and encrypted for the phone', async () => {
  const id = crypto.randomUUID();
  const checkIn = makeReflectionWrite({ recordType: 'CHECK_IN', contextCode: 'HOBBY', moodCode: 'GOOD' },
    id, '2026-12-12T12:00:00Z');
  assert.equal(checkIn.id, id);
  assert.equal(checkIn.recordType, 'CHECK_IN');
  const journal = makeReflectionWrite({ recordType: 'JOURNAL', entryDate: '2026-12-12',
    body: '  A good pause  ', isPrivate: true }, crypto.randomUUID(), '2026-12-12T12:01:00Z');
  assert.equal(journal.body, 'A good pause');
  assert.throws(() => makeReflectionWrite({ recordType: 'JOURNAL', entryDate: '2026-12-12',
    body: 'x'.repeat(8001), isPrivate: true }, crypto.randomUUID(), '2026-12-12T12:01:00Z'));
  assert.throws(() => makeReflectionWrite({ recordType: 'CHECK_IN', contextCode: 'HOBBY', moodCode: 'UNKNOWN' },
    crypto.randomUUID(), '2026-12-12T12:01:00Z'));
  const key = encode(crypto.getRandomValues(new Uint8Array(32)));
  const envelopeId = crypto.randomUUID();
  const sender = crypto.randomUUID();
  const recipient = crypto.randomUUID();
  const encrypted = await encryptRelay(key, envelopeId, sender, recipient, journal);
  assert.deepEqual(await decryptRelay(key, envelopeId, sender, recipient,
    encrypted.nonce, encrypted.ciphertext), journal);
  await assert.rejects(decryptRelay(key, envelopeId, recipient, sender, encrypted.nonce, encrypted.ciphertext));
});

test('phone reflection responses require valid records and confirmation IDs', () => {
  const id = crypto.randomUUID();
  const generatedAt = '2026-12-12T12:02:00Z';
  const response = { version: 1, type: 'REFLECTION_SNAPSHOT', id: crypto.randomUUID(), generatedAt,
    snapshot: { entries: [{ id, entryDate: '2026-12-12', body: 'A good pause', truncated: false,
      isPrivate: true, updatedAt: generatedAt }], checkIns: [{ id: crypto.randomUUID(),
      occurredAt: generatedAt, contextCode: 'HOBBY', moodCode: 'GOOD' }] } };
  assert.equal(parseReflectionSnapshot(response).entries[0].body, 'A good pause');
  assert.throws(() => parseReflectionSnapshot({ ...response, snapshot: { ...response.snapshot,
    entries: [{ ...response.snapshot.entries[0], body: 'x'.repeat(8001) }] } }));
  assert.deepEqual(parseReflectionReceipt({ version: 1, type: 'REFLECTION_APPLIED', id,
    appliedAt: generatedAt }), { id, appliedAt: generatedAt });
  assert.throws(() => parseReflectionReceipt({ version: 1, type: 'REFLECTION_APPLIED', id: 'bad',
    appliedAt: generatedAt }));
});
