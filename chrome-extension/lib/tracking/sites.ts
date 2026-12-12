export type SiteClass = { riskLevel: 'HIGH' | 'MEDIUM' | 'SAFE'; categoryCode: string };

const known: ReadonlyArray<[string, SiteClass]> = [
  ['instagram.com', { riskLevel: 'HIGH', categoryCode: 'SOCIAL' }],
  ['tiktok.com', { riskLevel: 'HIGH', categoryCode: 'SOCIAL' }],
  ['facebook.com', { riskLevel: 'HIGH', categoryCode: 'SOCIAL' }],
  ['x.com', { riskLevel: 'HIGH', categoryCode: 'SOCIAL' }],
  ['twitter.com', { riskLevel: 'HIGH', categoryCode: 'SOCIAL' }],
  ['reddit.com', { riskLevel: 'HIGH', categoryCode: 'SOCIAL' }],
  ['pinterest.com', { riskLevel: 'HIGH', categoryCode: 'SOCIAL' }],
  ['tumblr.com', { riskLevel: 'HIGH', categoryCode: 'SOCIAL' }],
  ['snapchat.com', { riskLevel: 'HIGH', categoryCode: 'SOCIAL' }],
  ['youtube.com', { riskLevel: 'HIGH', categoryCode: 'VIDEO' }],
  ['twitch.tv', { riskLevel: 'HIGH', categoryCode: 'VIDEO' }],
  ['discord.com', { riskLevel: 'MEDIUM', categoryCode: 'MESSAGING' }],
  ['whatsapp.com', { riskLevel: 'MEDIUM', categoryCode: 'MESSAGING' }],
  ['telegram.org', { riskLevel: 'MEDIUM', categoryCode: 'MESSAGING' }],
  ['messenger.com', { riskLevel: 'MEDIUM', categoryCode: 'MESSAGING' }],
  ['slack.com', { riskLevel: 'MEDIUM', categoryCode: 'WORK' }],
  ['gmail.com', { riskLevel: 'MEDIUM', categoryCode: 'WORK' }],
  ['outlook.com', { riskLevel: 'MEDIUM', categoryCode: 'WORK' }],
  ['linkedin.com', { riskLevel: 'MEDIUM', categoryCode: 'WORK' }],
  ['netflix.com', { riskLevel: 'MEDIUM', categoryCode: 'VIDEO' }],
];

export function defaultSiteClasses(): Array<{ site: string; riskLevel: SiteClass['riskLevel']; categoryCode: string }> {
  return known.map(([site, settings]) => ({ site, ...settings }));
}

export function siteFromUrl(raw: string | undefined): string | null {
  if (!raw) return null;
  try {
    const url = new URL(raw);
    if (url.protocol !== 'https:' && url.protocol !== 'http:') return null;
    const host = url.hostname.toLowerCase().replace(/^www\./, '').replace(/\.$/, '');
    return validSite(host) ? host : null;
  } catch { return null; }
}

export function classifySite(site: string, phoneClasses?: ReadonlyMap<string, SiteClass>): SiteClass {
  if (!validSite(site)) return { riskLevel: 'SAFE', categoryCode: 'OTHER' };
  if (phoneClasses) {
    let domain = site;
    while (domain.includes('.')) {
      const chosen = phoneClasses.get(domain);
      if (chosen) return chosen;
      domain = domain.slice(domain.indexOf('.') + 1);
    }
  }
  return known.find(([domain]) => site === domain || site.endsWith(`.${domain}`))?.[1]
    ?? { riskLevel: 'SAFE', categoryCode: 'OTHER' };
}

function validSite(host: string): boolean {
  return /^[a-z0-9.-]{1,253}$/.test(host) && !host.includes('..') && !host.startsWith('.') && !host.endsWith('.');
}
