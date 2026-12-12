import assert from 'node:assert/strict';
import { test } from 'node:test';
import { parseSettingsCache, parseSettingsSnapshot } from '../lib/settings/contract.ts';
import { advanceTracking, emptyTracking } from '../lib/tracking/rules.ts';
import { classifySite } from '../lib/tracking/sites.ts';
import { decryptRelay, encode, encryptRelay } from '../lib/relay-crypto.ts';

const snapshot = { version: 1, type: 'SETTINGS_SNAPSHOT', id: crypto.randomUUID(),
  generatedAt: '2026-12-12T12:00:00Z', snapshot: {
    settings: { bedtime: '23:00', work: { start: '09:00', end: '18:00',
      days: ['MONDAY', 'TUESDAY', 'WEDNESDAY', 'THURSDAY', 'FRIDAY'] },
      goalActivity: 'guitar', goalSessionMinutes: 20 },
    sites: [{ site: 'youtube.com', riskLevel: 'SAFE', categoryCode: 'VIDEO', source: 'USER' }],
    totalSites: 1, partial: false } };

test('phone settings cross the encrypted relay and stay account scoped', async () => {
  const parsed = parseSettingsSnapshot(snapshot);
  assert.equal(parsed.settings.bedtime, '23:00');
  assert.equal(parsed.sites[0].riskLevel, 'SAFE');
  const key = encode(crypto.getRandomValues(new Uint8Array(32)));
  const envelopeId = crypto.randomUUID();
  const sender = crypto.randomUUID();
  const recipient = crypto.randomUUID();
  const encrypted = await encryptRelay(key, envelopeId, sender, recipient, snapshot);
  assert.deepEqual(await decryptRelay(key, envelopeId, sender, recipient,
    encrypted.nonce, encrypted.ciphertext), snapshot);
  const cache = { accountId: 'owner', senderDeviceId: sender, sequence: 10,
    receivedAt: '2026-12-12T12:01:00Z', ...parsed };
  assert.equal(parseSettingsCache(cache, 'owner')?.sites[0].source, 'USER');
  assert.equal(parseSettingsCache(cache, 'another-account'), null);
  assert.throws(() => parseSettingsSnapshot({ ...snapshot, snapshot: { ...snapshot.snapshot,
    sites: [{ ...snapshot.snapshot.sites[0], site: 'youtube.com/private' }] } }));
});

test('Android Fine choice suppresses Chrome pattern events, including subdomains', () => {
  const override = new Map([['youtube.com', { riskLevel: 'SAFE', categoryCode: 'VIDEO' }]]);
  const classify = site => classifySite(site, override);
  assert.equal(classifySite('youtube.com').riskLevel, 'HIGH');
  assert.equal(classify('m.youtube.com').riskLevel, 'SAFE');
  let state = emptyTracking('account');
  ({ state } = advanceTracking(state, 'youtube.com', 0, true, classify));
  const events = [];
  for (let minute = 1; minute <= 35; minute += 1) {
    const result = advanceTracking(state, 'youtube.com', minute * 60_000, true, classify);
    state = result.state; events.push(...result.events);
  }
  assert.equal(events.length, 0);
});
