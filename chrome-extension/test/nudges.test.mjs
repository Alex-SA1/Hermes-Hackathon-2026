import assert from 'node:assert/strict';
import { test } from 'node:test';
import { eligibleNudge } from '../lib/nudges/contract.ts';
import { makeReflectionWrite } from '../lib/reflection/contract.ts';
import { parseSettingsSnapshot } from '../lib/settings/contract.ts';
import { advanceTracking, emptyTracking } from '../lib/tracking/rules.ts';

const policy = { enabled: true, ruleVersion: 'chrome-1', maxSeverity: 1,
  patterns: ['LONG_BROWSE', 'BROWSER_SWITCHING'] };
const settings = { version: 1, type: 'SETTINGS_SNAPSHOT', generatedAt: '2026-12-12T12:00:00Z',
  snapshot: { settings: { bedtime: null, work: null, goalActivity: null, goalSessionMinutes: null },
    sites: [], totalSites: 0, partial: false, nudgePolicy: policy } };

test('only phone-authorized, active browser patterns create a prompt', () => {
  const parsed = parseSettingsSnapshot(settings);
  assert.deepEqual(parsed.nudgePolicy, policy);
  let state = emptyTracking('account');
  ({ state } = advanceTracking(state, 'youtube.com', 0));
  const events = [];
  for (let minute = 1; minute <= 35; minute++) {
    const result = advanceTracking(state, 'youtube.com', minute * 60_000);
    state = result.state; events.push(...result.events);
  }
  assert.equal(events.length, 2);
  assert.equal(eligibleNudge(events[0], 'youtube.com', parsed.nudgePolicy), true);
  assert.equal(eligibleNudge(events[1], 'youtube.com', parsed.nudgePolicy), false);
  assert.equal(eligibleNudge(events[0], 'another.com', parsed.nudgePolicy), false);
  assert.equal(eligibleNudge(events[0], 'youtube.com', null), false);
  assert.equal(eligibleNudge(events[0], 'youtube.com', { ...policy, enabled: false }), false);
  assert.throws(() => parseSettingsSnapshot({ ...settings, snapshot: { ...settings.snapshot,
    nudgePolicy: { ...policy, maxSeverity: 99 } } }));
});

test('explicit pause choices become bounded, stable private check-ins for Android', () => {
  const id = crypto.randomUUID();
  const eventId = crypto.randomUUID();
  const write = makeReflectionWrite({ recordType: 'NUDGE_RESPONSE', patternEventId: eventId,
    site: 'youtube.com', choice: 'TAKE_BREAK' }, id, '2026-12-12T12:00:00Z');
  assert.deepEqual(write, { version: 1, type: 'REFLECTION_WRITE', id,
    recordType: 'NUDGE_RESPONSE', occurredAt: '2026-12-12T12:00:00Z',
    patternEventId: eventId, site: 'youtube.com', choice: 'TAKE_BREAK' });
  assert.throws(() => makeReflectionWrite({ recordType: 'NUDGE_RESPONSE', patternEventId: eventId,
    site: 'youtube.com/private', choice: 'CONTINUE' }, id, '2026-12-12T12:00:00Z'));
  assert.throws(() => makeReflectionWrite({ recordType: 'NUDGE_RESPONSE', patternEventId: eventId,
    site: 'youtube.com', choice: 'BLOCK' }, id, '2026-12-12T12:00:00Z'));
});
