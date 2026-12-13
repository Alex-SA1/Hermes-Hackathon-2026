import { classifySite, type SiteClass } from './sites.ts';

const MINUTE = 60_000;
const DAY = 24 * 60 * MINUTE;
const WINDOW = 5 * MINUTE;

export type Visit = { site: string; startedAt: number; durationMs: number };
export type ActiveVisit = Visit & { observedAt: number; emitted15: boolean; emitted30: boolean };
export type TrackingState = {
  accountId: string;
  active: ActiveVisit | null;
  visits: Visit[];
  lastSwitchEventAt: number;
};
export type BrowserPatternEvent = {
  version: 1;
  type: 'PATTERN_EVENT';
  id: string;
  app: { site: string; riskLevel: 'HIGH' | 'MEDIUM'; categoryCode: string };
  patternCode: 'LONG_BROWSE' | 'BROWSER_SWITCHING';
  occurredAt: string;
  severity: 1 | 2;
  ruleVersion: 'chrome-1' | 'chrome-demo-1';
  evidence: Record<string, number>;
};

export function emptyTracking(accountId: string): TrackingState {
  return { accountId, active: null, visits: [], lastSwitchEventAt: 0 };
}

export function advanceTracking(state: TrackingState, site: string | null, now: number,
    countPreviousTime = true, classify: (site: string) => SiteClass = classifySite):
    { state: TrackingState; events: BrowserPatternEvent[] } {
  const next: TrackingState = { ...state,
    active: state.active ? { ...state.active } : null,
    visits: state.visits.filter(visit => visit.startedAt >= now - 8 * DAY
      && classify(visit.site).riskLevel !== 'SAFE'),
  };
  const events: BrowserPatternEvent[] = [];
  if (next.active) {
    const delta = now - next.active.observedAt;
    if (delta < 0 || delta > 90_000) {
      if (next.active.durationMs >= 2_000 && classify(next.active.site).riskLevel !== 'SAFE')
        next.visits.push({ site: next.active.site, startedAt: next.active.startedAt,
          durationMs: next.active.durationMs });
      next.active = null; // Sleep, browser restart, or a suspended worker is a break in attention.
    }
  }
  if (next.active) {
    const delta = now - next.active.observedAt;
    if (countPreviousTime && delta > 0 && delta <= 90_000) next.active.durationMs += delta;
    next.active.observedAt = now;
    const risk = classify(next.active.site);
    if (risk.riskLevel === 'HIGH') {
      for (const [minutes, severity, flag] of [[15, 1, 'emitted15'], [30, 2, 'emitted30']] as const) {
        if (next.active.durationMs >= minutes * MINUTE && !next.active[flag]) {
          next.active[flag] = true;
          events.push(pattern(next.active.site, 'LONG_BROWSE', severity, now,
            { activeMinutes: minutes }, classify));
        }
      }
    }
  }
  if (next.active?.site === site) return { state: next, events };
  if (next.active && next.active.durationMs >= 2_000
      && classify(next.active.site).riskLevel !== 'SAFE') {
    next.visits.push({ site: next.active.site, startedAt: next.active.startedAt,
      durationMs: next.active.durationMs });
    if (next.visits.length > 5_000) next.visits = next.visits.slice(-5_000);
  }
  next.active = site ? { site, startedAt: now, observedAt: now, durationMs: 0,
    emitted15: false, emitted30: false } : null;
  if (site && classify(site).riskLevel !== 'SAFE') {
    const switching = detectSwitching(next, now, classify);
    if (switching) {
      events.push(switching);
      next.lastSwitchEventAt = now;
    }
  }
  return { state: next, events };
}

function pattern(site: string, patternCode: BrowserPatternEvent['patternCode'],
    severity: 1 | 2, now: number, evidence: Record<string, number>,
    classify: (site: string) => SiteClass): BrowserPatternEvent {
  const category = classify(site);
  if (category.riskLevel === 'SAFE') throw new Error('Safe sites cannot create pattern events');
  return { version: 1, type: 'PATTERN_EVENT', id: crypto.randomUUID(),
    app: { site, riskLevel: category.riskLevel, categoryCode: category.categoryCode },
    patternCode, occurredAt: new Date(now).toISOString(), severity, ruleVersion: 'chrome-1', evidence };
}

function detectSwitching(state: TrackingState, now: number,
    classify: (site: string) => SiteClass): BrowserPatternEvent | null {
  if (!state.visits.some(visit => visit.startedAt <= now - 7 * DAY)) return null;
  const recent = [...state.visits.filter(visit => visit.startedAt >= Math.max(now - WINDOW, state.lastSwitchEventAt)),
    ...(state.active ? [{ site: state.active.site, startedAt: now, durationMs: 0 }] : [])];
  const switches = countSwitches(recent);
  if (switches < 8 || new Set(recent.map(visit => visit.site)).size < 3) return null;
  if (median(recent.slice(0, -1).map(visit => visit.durationMs)) > 30_000) return null;
  const usual = median(Array.from({ length: 7 }, (_, index) => {
    const target = new Date(now);
    target.setDate(target.getDate() - index - 1);
    const visits = state.visits.filter(visit => {
      const date = new Date(visit.startedAt);
      return date.getFullYear() === target.getFullYear() && date.getMonth() === target.getMonth()
        && date.getDate() === target.getDate() && date.getHours() === new Date(now).getHours();
    });
    return busiestWindow(visits);
  }));
  if (switches < 1.5 * usual) return null;
  const counts = new Map<string, number>();
  recent.forEach(visit => counts.set(visit.site, (counts.get(visit.site) ?? 0) + 1));
  const site = [...counts].sort((a, b) => b[1] - a[1])[0]?.[0];
  if (!site) return null;
  return pattern(site, 'BROWSER_SWITCHING', 1, now,
    { switches, sites: counts.size, windowMinutes: 5 }, classify);
}

function countSwitches(visits: Visit[]): number {
  return visits.slice(1).filter((visit, index) => visit.site !== visits[index]?.site).length;
}

function busiestWindow(visits: Visit[]): number {
  return Math.max(0, ...visits.map(first => countSwitches(visits.filter(visit =>
    visit.startedAt >= first.startedAt && visit.startedAt < first.startedAt + WINDOW))));
}

function median(values: number[]): number {
  if (!values.length) return 0;
  const sorted = [...values].sort((a, b) => a - b);
  const middle = Math.floor(sorted.length / 2);
  return sorted.length % 2 ? sorted[middle]! : (sorted[middle - 1]! + sorted[middle]!) / 2;
}
