import assert from 'node:assert/strict';
import { test } from 'node:test';
import { advanceTracking, emptyTracking } from '../lib/tracking/rules.ts';
import { classifySite, siteFromUrl } from '../lib/tracking/sites.ts';

test('only site hosts are kept and unknown sites are safe', () => {
  assert.equal(siteFromUrl('https://www.instagram.com/private/path?token=secret'), 'instagram.com');
  assert.equal(siteFromUrl('chrome://settings/'), null);
  assert.equal(classifySite('fakeinstagram.com').riskLevel, 'SAFE');
  assert.equal(classifySite('m.instagram.com').riskLevel, 'HIGH');
});

test('active high-risk browsing emits one 15-minute and one 30-minute event', () => {
  let state = emptyTracking('account');
  let events = [];
  ({ state } = advanceTracking(state, 'youtube.com', 0));
  for (let minute = 1; minute <= 35; minute += 1) {
    const result = advanceTracking(state, 'youtube.com', minute * 60_000);
    state = result.state;
    events.push(...result.events);
  }
  assert.deepEqual(events.map(event => [event.patternCode, event.severity]),
    [['LONG_BROWSE', 1], ['LONG_BROWSE', 2]]);
  assert.equal(events.every(event => event.app.site === 'youtube.com'), true);
  assert.equal(JSON.stringify(events).includes('path'), false);
});

test('switching waits for seven days of history and a short-stay episode', () => {
  const now = 9 * 24 * 60 * 60_000;
  const recent = ['instagram.com', 'youtube.com', 'reddit.com', 'instagram.com', 'youtube.com',
    'reddit.com', 'instagram.com', 'youtube.com'].map((site, index) =>
    ({ site, startedAt: now - 80_000 + index * 10_000, durationMs: 10_000 }));
  const withoutBaseline = { ...emptyTracking('account'), visits: recent };
  assert.equal(advanceTracking(withoutBaseline, 'reddit.com', now).events.length, 0);
  const withBaseline = { ...withoutBaseline,
    visits: [{ site: 'instagram.com', startedAt: now - 7 * 24 * 60 * 60_000 - 1_000,
      durationMs: 10_000 }, ...recent] };
  const result = advanceTracking(withBaseline, 'reddit.com', now);
  assert.equal(result.events.length, 1);
  assert.equal(result.events[0].patternCode, 'BROWSER_SWITCHING');
  assert.equal(advanceTracking(result.state, 'reddit.com', now + 1_000).events.length, 0);
});

test('idle gaps do not count as active use', () => {
  let state = emptyTracking('account');
  ({ state } = advanceTracking(state, 'instagram.com', 0));
  const result = advanceTracking(state, null, 20 * 60_000, false);
  assert.equal(result.events.length, 0);
});

test('a suspended worker does not join two separate browsing sessions', () => {
  let state = emptyTracking('account');
  ({ state } = advanceTracking(state, 'instagram.com', 0));
  for (let minute = 1; minute <= 14; minute += 1)
    ({ state } = advanceTracking(state, 'instagram.com', minute * 60_000));
  const resumed = advanceTracking(state, 'instagram.com', 30 * 60_000);
  assert.equal(resumed.events.length, 0);
  assert.equal(resumed.state.active.durationMs, 0);
});
