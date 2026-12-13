import type { BrowserPatternEvent } from '../tracking/rules';
import type { NudgePolicy } from '../settings/contract';

export type NudgeChoice = 'CONTINUE' | 'TAKE_BREAK';
export type NudgeTicket = { eventId: string; site: string; patternCode: BrowserPatternEvent['patternCode'];
  occurredAt: string; visitStartedAt: number | null; responseId: string | null;
  choice: NudgeChoice | null; chosenAt: string | null; dismissed: boolean; isDemo?: boolean };

/** A phone policy is required; a notification never comes from an unverified local guess alone. */
export function eligibleNudge(event: BrowserPatternEvent, activeSite: string | null,
    policy: NudgePolicy | null): boolean {
  return !!activeSite && !!policy?.enabled && policy.ruleVersion === event.ruleVersion
    && policy.patterns.includes(event.patternCode) && event.severity <= policy.maxSeverity
    && (event.patternCode !== 'LONG_BROWSE' || event.app.site === activeSite);
}
