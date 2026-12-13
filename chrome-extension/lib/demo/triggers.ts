import type { BrowserPatternEvent } from '../tracking/rules.ts';

export type DemoTrigger = 'LONG_BROWSE' | 'BROWSER_SWITCHING';

/** Explicit sample events use the same validated relay contract as detected browser activity. */
export function demoPattern(trigger: DemoTrigger, id: string, occurredAt: string): BrowserPatternEvent {
  if (trigger === 'LONG_BROWSE') return {
    version: 1, type: 'PATTERN_EVENT', id,
    app: { site: 'instagram.com', riskLevel: 'HIGH', categoryCode: 'SOCIAL' },
    patternCode: trigger, occurredAt, severity: 1, ruleVersion: 'chrome-demo-1',
    evidence: { activeMinutes: 15 },
  };
  return {
    version: 1, type: 'PATTERN_EVENT', id,
    app: { site: 'instagram.com', riskLevel: 'HIGH', categoryCode: 'SOCIAL' },
    patternCode: trigger, occurredAt, severity: 1, ruleVersion: 'chrome-demo-1',
    evidence: { switches: 8, sites: 3, windowMinutes: 5 },
  };
}
