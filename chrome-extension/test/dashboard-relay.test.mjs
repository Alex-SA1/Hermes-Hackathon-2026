import assert from 'node:assert/strict';
import { test } from 'node:test';
import { parseDashboardSnapshot, parseDashboardCache } from '../lib/dashboard.ts';
import { decryptRelay, encode, encryptRelay } from '../lib/relay-crypto.ts';

const summary = {
  reclaimedMinutes: 45, urgesResisted: 2, swaps: 3,
  goalActivity: 'guitar practice', goalSessionMinutes: 15, goalEquivalent: 3,
  trend: Array.from({ length: 14 }, (_, index) => ({
    date: new Date(Date.UTC(2026, 11, index + 1)).toISOString().slice(0, 10), patterns: index % 3,
  })),
  peakHours: [{ hour: 21, patterns: 4 }], currentWeekPatterns: 5,
  previousWeekPatterns: 9, unlockedBadgeCount: 1, badgeCount: 1,
  badgeHighlights: [{ id: 'QUIET_NO', title: 'A Quiet No', symbol: '◕',
    kind: 'BOUNCE', earnedAt: '2026-12-10T18:00:00Z' }],
  badges: [{ id: 'QUIET_NO', title: 'A Quiet No', symbol: '◕', kind: 'BOUNCE',
    target: 1, count: 1, description: 'Record a moment when you chose to pause.',
    meaning: 'You noticed an urge and made your own choice.', earnedAt: '2026-12-10T18:00:00Z' }],
  recentSwaps: [{ activity: 'guitar practice', minutes: 15, date: '2026-12-11' }],
};

test('phone summary survives encrypted relay and rejects changed routing', async () => {
  const key = encode(crypto.getRandomValues(new Uint8Array(32)));
  const id = crypto.randomUUID();
  const sender = crypto.randomUUID();
  const recipient = crypto.randomUUID();
  const payload = { version: 1, type: 'DASHBOARD_SNAPSHOT', id: crypto.randomUUID(),
    generatedAt: '2026-12-12T12:00:00Z', summary };
  const encrypted = await encryptRelay(key, id, sender, recipient, payload);
  const decoded = await decryptRelay(key, id, sender, recipient, encrypted.nonce, encrypted.ciphertext);
  assert.deepEqual(parseDashboardSnapshot(decoded), { generatedAt: payload.generatedAt, summary });
  await assert.rejects(decryptRelay(key, id, sender, crypto.randomUUID(),
    encrypted.nonce, encrypted.ciphertext));
});

test('dashboard rejects malformed summaries and ignores a different account cache', () => {
  const payload = { version: 1, type: 'DASHBOARD_SNAPSHOT', id: crypto.randomUUID(),
    generatedAt: '2026-12-12T12:00:00Z', summary };
  assert.throws(() => parseDashboardSnapshot({ ...payload, summary: { ...summary,
    reclaimedMinutes: -1 } }));
  assert.throws(() => parseDashboardSnapshot({ ...payload, summary: { ...summary,
    trend: summary.trend.slice(1) } }));
  assert.throws(() => parseDashboardSnapshot({ ...payload, summary: { ...summary,
    badges: [{ ...summary.badges[0], count: 2 }] } }));
  const old = parseDashboardSnapshot({ ...payload, summary: { ...summary, badges: undefined } });
  assert.equal(old.summary.badges, null);
  assert.equal(parseDashboardCache({ accountId: 'other', senderDeviceId: crypto.randomUUID(),
    generatedAt: payload.generatedAt, receivedAt: payload.generatedAt, summary }, 'current'), null);
});
