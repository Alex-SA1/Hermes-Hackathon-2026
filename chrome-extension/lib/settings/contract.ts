export type SiteSetting = { site: string; riskLevel: 'HIGH' | 'MEDIUM' | 'SAFE';
  categoryCode: string; source: 'DEFAULT' | 'USER' };
export type PhoneSettings = { bedtime: string | null; work: { start: string; end: string; days: string[] } | null;
  goalActivity: string | null; goalSessionMinutes: number | null };
export type NudgePolicy = { enabled: boolean; ruleVersion: 'chrome-1'; maxSeverity: 1 | 2;
  patterns: Array<'LONG_BROWSE' | 'BROWSER_SWITCHING'> };
export type SettingsSnapshot = { generatedAt: string; settings: PhoneSettings; sites: SiteSetting[];
  totalSites: number; partial: boolean; nudgePolicy: NudgePolicy | null };
export type SettingsCache = SettingsSnapshot & { accountId: string; senderDeviceId: string;
  sequence: number; receivedAt: string };

const clock = /^([01]\d|2[0-3]):[0-5]\d(?::[0-5]\d(?:\.\d+)?)?$/;
const days = new Set(['MONDAY', 'TUESDAY', 'WEDNESDAY', 'THURSDAY', 'FRIDAY', 'SATURDAY', 'SUNDAY']);
const siteName = /^[a-z0-9.-]{1,253}$/;
function record(value: unknown): Record<string, unknown> {
  if (!value || typeof value !== 'object' || Array.isArray(value)) throw new Error('Invalid settings');
  return value as Record<string, unknown>;
}
function nullableClock(value: unknown): string | null {
  if (value === null) return null;
  if (typeof value !== 'string' || !clock.test(value)) throw new Error('Invalid time');
  return value;
}
export function parseSettingsSnapshot(value: unknown): SettingsSnapshot {
  const message = record(value);
  if (message.version !== 1 || message.type !== 'SETTINGS_SNAPSHOT'
      || typeof message.generatedAt !== 'string' || Number.isNaN(Date.parse(message.generatedAt)))
    throw new Error('Invalid settings snapshot');
  const snapshot = record(message.snapshot);
  let nudgePolicy: NudgePolicy | null = null;
  if (snapshot.nudgePolicy !== undefined && snapshot.nudgePolicy !== null) {
    const policy = record(snapshot.nudgePolicy);
    if (typeof policy.enabled !== 'boolean' || policy.ruleVersion !== 'chrome-1'
        || (policy.maxSeverity !== 1 && policy.maxSeverity !== 2)
        || !Array.isArray(policy.patterns) || policy.patterns.length > 2
        || !policy.patterns.every(code => code === 'LONG_BROWSE' || code === 'BROWSER_SWITCHING')
        || new Set(policy.patterns).size !== policy.patterns.length) throw new Error('Invalid prompt policy');
    nudgePolicy = { enabled: policy.enabled, ruleVersion: 'chrome-1',
      maxSeverity: policy.maxSeverity, patterns: policy.patterns };
  }
  const rawSettings = record(snapshot.settings);
  const bedtime = nullableClock(rawSettings.bedtime);
  let work: PhoneSettings['work'] = null;
  if (rawSettings.work !== null) {
    const rawWork = record(rawSettings.work);
    const start = nullableClock(rawWork.start);
    const end = nullableClock(rawWork.end);
    if (!start || !end || !Array.isArray(rawWork.days) || rawWork.days.length < 1
        || rawWork.days.length > 7 || !rawWork.days.every(day => typeof day === 'string' && days.has(day))
        || new Set(rawWork.days).size !== rawWork.days.length) throw new Error('Invalid work schedule');
    work = { start, end, days: rawWork.days as string[] };
  }
  const goalActivity = rawSettings.goalActivity;
  const goalSessionMinutes = rawSettings.goalSessionMinutes;
  if ((goalActivity === null) !== (goalSessionMinutes === null)
      || (goalActivity !== null && (typeof goalActivity !== 'string' || !goalActivity.trim()
        || goalActivity.length > 240 || typeof goalSessionMinutes !== 'number'
        || !Number.isInteger(goalSessionMinutes) || goalSessionMinutes < 1 || goalSessionMinutes > 10_080)))
    throw new Error('Invalid goal');
  if (!Array.isArray(snapshot.sites) || snapshot.sites.length > 500
      || typeof snapshot.totalSites !== 'number' || !Number.isSafeInteger(snapshot.totalSites)
      || snapshot.totalSites < snapshot.sites.length || snapshot.totalSites > 1_000_000
      || typeof snapshot.partial !== 'boolean'
      || snapshot.partial !== (snapshot.totalSites > snapshot.sites.length)) throw new Error('Invalid site list');
  const seen = new Set<string>();
  const sites = snapshot.sites.map(value => {
    const row = record(value);
    if (typeof row.site !== 'string' || !siteName.test(row.site) || !row.site.includes('.')
        || row.site.startsWith('.') || row.site.endsWith('.') || row.site.includes('..')
        || !['HIGH', 'MEDIUM', 'SAFE'].includes(String(row.riskLevel))
        || typeof row.categoryCode !== 'string' || !/^[A-Z_]{1,40}$/.test(row.categoryCode)
        || !['DEFAULT', 'USER'].includes(String(row.source)) || seen.has(row.site))
      throw new Error('Invalid site class');
    seen.add(row.site);
    return { site: row.site, riskLevel: row.riskLevel,
      categoryCode: row.categoryCode, source: row.source } as SiteSetting;
  });
  return { generatedAt: message.generatedAt, settings: { bedtime, work,
    goalActivity: goalActivity as string | null, goalSessionMinutes: goalSessionMinutes as number | null },
    sites, totalSites: snapshot.totalSites, partial: snapshot.partial, nudgePolicy };
}

export function parseSettingsCache(value: unknown, accountId: string): SettingsCache | null {
  try {
    const row = record(value);
    if (row.accountId !== accountId || typeof row.senderDeviceId !== 'string'
        || typeof row.sequence !== 'number' || !Number.isSafeInteger(row.sequence) || row.sequence < 1
        || typeof row.receivedAt !== 'string' || Number.isNaN(Date.parse(row.receivedAt))) return null;
    const parsed = parseSettingsSnapshot({ version: 1, type: 'SETTINGS_SNAPSHOT',
      generatedAt: row.generatedAt, snapshot: { settings: row.settings, sites: row.sites,
        totalSites: row.totalSites, partial: row.partial, nudgePolicy: row.nudgePolicy } });
    return { accountId, senderDeviceId: row.senderDeviceId, sequence: row.sequence,
      receivedAt: row.receivedAt, ...parsed };
  } catch { return null; }
}
