export type BadgeProgress = {
  id: string;
  title: string;
  symbol: string;
  kind: 'BOUNCE' | 'REFLECTION';
  target: number;
  count: number;
  description: string;
  meaning: string;
  earnedAt: string | null;
};

export type DashboardSummary = {
  reclaimedMinutes: number;
  urgesResisted: number;
  swaps: number;
  goalActivity: string | null;
  goalSessionMinutes: number | null;
  goalEquivalent: number | null;
  trend: { date: string; patterns: number }[];
  peakHours: { hour: number; patterns: number }[];
  currentWeekPatterns: number;
  previousWeekPatterns: number;
  unlockedBadgeCount: number;
  badgeCount: number;
  badgeHighlights: { id: string; title: string; symbol: string; kind: 'BOUNCE' | 'REFLECTION'; earnedAt: string }[];
  badges: BadgeProgress[] | null;
  recentSwaps: { activity: string; minutes: number; date: string }[];
};

export type DashboardCache = {
  accountId: string;
  senderDeviceId: string;
  generatedAt: string;
  receivedAt: string;
  summary: DashboardSummary;
};

function record(value: unknown): Record<string, unknown> {
  if (!value || typeof value !== 'object' || Array.isArray(value)) throw new Error('Invalid dashboard data');
  return value as Record<string, unknown>;
}

function integer(value: unknown, max = 1_000_000): number {
  if (typeof value !== 'number' || !Number.isSafeInteger(value) || value < 0 || value > max)
    throw new Error('Invalid dashboard count');
  return value;
}

function string(value: unknown, max: number): string {
  if (typeof value !== 'string' || value.length < 1 || value.length > max)
    throw new Error('Invalid dashboard text');
  return value;
}

function date(value: unknown): string {
  const text = string(value, 10);
  const parsed = new Date(`${text}T00:00:00Z`);
  if (!/^\d{4}-\d{2}-\d{2}$/.test(text) || Number.isNaN(parsed.getTime())
      || parsed.toISOString().slice(0, 10) !== text)
    throw new Error('Invalid dashboard date');
  return text;
}

function instant(value: unknown): string {
  const text = string(value, 40);
  if (!/^\d{4}-\d{2}-\d{2}T\d{2}:\d{2}:\d{2}(?:\.\d+)?Z$/.test(text)
      || Number.isNaN(Date.parse(text))) throw new Error('Invalid dashboard time');
  return text;
}

function array(value: unknown, max: number): unknown[] {
  if (!Array.isArray(value) || value.length > max) throw new Error('Invalid dashboard list');
  return value;
}

function optionalString(value: unknown, max: number): string | null {
  return value === null ? null : string(value, max);
}

function optionalCount(value: unknown): number | null {
  return value === null ? null : integer(value);
}

export function parseDashboardSnapshot(value: unknown): { generatedAt: string; summary: DashboardSummary } {
  const payload = record(value);
  if (payload.version !== 1 || payload.type !== 'DASHBOARD_SNAPSHOT'
      || !/^[0-9a-f-]{36}$/i.test(string(payload.id, 36))) throw new Error('Invalid dashboard version');
  const generatedAt = instant(payload.generatedAt);
  const row = record(payload.summary);
  const trend = array(row.trend, 14).map(entry => {
    const item = record(entry);
    return { date: date(item.date), patterns: integer(item.patterns) };
  });
  if (trend.length !== 14) throw new Error('Incomplete dashboard trend');
  const peakHours = array(row.peakHours, 3).map(entry => {
    const item = record(entry);
    return { hour: integer(item.hour, 23), patterns: integer(item.patterns) };
  });
  const badgeHighlights = array(row.badgeHighlights, 3).map(entry => {
    const item = record(entry);
    if (item.kind !== 'BOUNCE' && item.kind !== 'REFLECTION') throw new Error('Invalid badge kind');
    const kind = item.kind as 'BOUNCE' | 'REFLECTION';
    return { id: string(item.id, 40), title: string(item.title, 80), symbol: string(item.symbol, 8),
      kind, earnedAt: instant(item.earnedAt) };
  });
  const badges = row.badges === undefined || row.badges === null ? null
    : array(row.badges, 100).map(entry => {
      const item = record(entry);
      if (item.kind !== 'BOUNCE' && item.kind !== 'REFLECTION') throw new Error('Invalid badge kind');
      const kind = item.kind as BadgeProgress['kind'];
      const target = integer(item.target);
      const count = integer(item.count);
      const earnedAt = item.earnedAt === null ? null : instant(item.earnedAt);
      if (target < 1 || count > target || (earnedAt !== null && count !== target))
        throw new Error('Invalid badge progress');
      return { id: string(item.id, 40), title: string(item.title, 80),
        symbol: string(item.symbol, 8), kind, target, count,
        description: string(item.description, 500), meaning: string(item.meaning, 500), earnedAt };
    });
  const recentSwaps = array(row.recentSwaps, 2).map(entry => {
    const item = record(entry);
    return { activity: string(item.activity, 240), minutes: integer(item.minutes, 240), date: date(item.date) };
  });
  const goalActivity = optionalString(row.goalActivity, 240);
  const goalSessionMinutes = optionalCount(row.goalSessionMinutes);
  const goalEquivalent = optionalCount(row.goalEquivalent);
  if ((goalActivity === null) !== (goalSessionMinutes === null)
      || (goalActivity === null) !== (goalEquivalent === null)) throw new Error('Invalid dashboard goal');
  const unlockedBadgeCount = integer(row.unlockedBadgeCount, 100);
  const badgeCount = integer(row.badgeCount, 100);
  if (badges && (badges.length !== badgeCount
      || badges.filter(badge => badge.earnedAt !== null).length !== unlockedBadgeCount
      || new Set(badges.map(badge => badge.id)).size !== badges.length))
    throw new Error('Inconsistent badge catalogue');
  return { generatedAt, summary: {
    reclaimedMinutes: integer(row.reclaimedMinutes), urgesResisted: integer(row.urgesResisted),
    swaps: integer(row.swaps), goalActivity, goalSessionMinutes, goalEquivalent,
    trend, peakHours, currentWeekPatterns: integer(row.currentWeekPatterns),
    previousWeekPatterns: integer(row.previousWeekPatterns),
    unlockedBadgeCount, badgeCount, badgeHighlights, badges, recentSwaps,
  } };
}

export function parseDashboardCache(value: unknown, accountId: string): DashboardCache | null {
  try {
    const row = record(value);
    if (row.accountId !== accountId) return null;
    const parsed = parseDashboardSnapshot({ version: 1, type: 'DASHBOARD_SNAPSHOT',
      id: '00000000-0000-0000-0000-000000000000', generatedAt: row.generatedAt, summary: row.summary });
    return { accountId, senderDeviceId: string(row.senderDeviceId, 36),
      receivedAt: instant(row.receivedAt), ...parsed };
  } catch { return null; }
}
