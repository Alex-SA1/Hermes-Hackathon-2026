import assert from 'node:assert/strict';
import { test } from 'node:test';
import { makeProgressAction, parseActionReceipt } from '../lib/actions/contract.ts';
import { decryptRelay, encode, encryptRelay } from '../lib/relay-crypto.ts';

test('quick actions have stable IDs, bounded swap details, and an encrypted relay shape', async () => {
  const id = crypto.randomUUID();
  const occurredAt = '2026-12-12T12:00:00Z';
  const urge = makeProgressAction({ actionType: 'URGE_RESISTED' }, id, occurredAt);
  assert.deepEqual(urge, { version: 1, type: 'PROGRESS_ACTION', id,
    actionType: 'URGE_RESISTED', occurredAt });
  const swap = makeProgressAction({ actionType: 'HABIT_SWAP', activity: '  guitar practice  ', minutes: 20 },
    crypto.randomUUID(), occurredAt);
  assert.equal(swap.activity, 'guitar practice');
  assert.equal(swap.minutes, 20);
  assert.throws(() => makeProgressAction({ actionType: 'HABIT_SWAP', activity: 'guitar', minutes: 0 }, id, occurredAt));
  assert.throws(() => makeProgressAction({ actionType: 'HABIT_SWAP', activity: ' ', minutes: 20 }, id, occurredAt));

  const key = encode(crypto.getRandomValues(new Uint8Array(32)));
  const envelopeId = crypto.randomUUID();
  const sender = crypto.randomUUID();
  const recipient = crypto.randomUUID();
  const encrypted = await encryptRelay(key, envelopeId, sender, recipient, swap);
  assert.deepEqual(await decryptRelay(key, envelopeId, sender, recipient,
    encrypted.nonce, encrypted.ciphertext), swap);
  await assert.rejects(decryptRelay(key, envelopeId, recipient, sender,
    encrypted.nonce, encrypted.ciphertext));
});

test('phone confirmation must name the same action and a valid time', () => {
  const id = crypto.randomUUID();
  const receipt = { version: 1, type: 'ACTION_APPLIED', id, actionId: id,
    appliedAt: '2026-12-12T12:01:00Z' };
  assert.deepEqual(parseActionReceipt(receipt), { actionId: id, appliedAt: receipt.appliedAt });
  assert.throws(() => parseActionReceipt({ ...receipt, actionId: crypto.randomUUID() }));
  assert.throws(() => parseActionReceipt({ ...receipt, appliedAt: 'tomorrow' }));
});
