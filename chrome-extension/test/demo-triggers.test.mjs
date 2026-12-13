import assert from 'node:assert/strict';
import { test } from 'node:test';
import { demoPattern } from '../lib/demo/triggers.ts';

test('browser demo triggers use valid marked relay events with distinct IDs', () => {
  const at = '2026-12-13T10:00:00.000Z';
  const browse = demoPattern('LONG_BROWSE', 'browse-id', at);
  const switching = demoPattern('BROWSER_SWITCHING', 'switch-id', at);
  assert.deepEqual(browse.app, { site: 'instagram.com', riskLevel: 'HIGH', categoryCode: 'SOCIAL' });
  assert.deepEqual(browse.evidence, { activeMinutes: 15 });
  assert.deepEqual(switching.evidence, { switches: 8, sites: 3, windowMinutes: 5 });
  assert.equal(browse.ruleVersion, 'chrome-demo-1');
  assert.equal(switching.ruleVersion, 'chrome-demo-1');
  assert.notEqual(browse.id, switching.id);
  assert.equal(JSON.stringify([browse, switching]).includes('https://'), false);
});
