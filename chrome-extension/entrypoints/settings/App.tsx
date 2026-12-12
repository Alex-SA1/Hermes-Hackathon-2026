import { useEffect, useMemo, useState } from 'react';
import { authState, verifySession, type AuthState } from '../../lib/auth';
import { parseSettingsCache, type SettingsCache, type SiteSetting } from '../../lib/settings/contract';
import { defaultSiteClasses } from '../../lib/tracking/sites';

const labels = { HIGH: 'Compulsive', MEDIUM: 'Sometimes', SAFE: 'Fine' } as const;
const dayLabels: Record<string, string> = { MONDAY: 'Mon', TUESDAY: 'Tue', WEDNESDAY: 'Wed',
  THURSDAY: 'Thu', FRIDAY: 'Fri', SATURDAY: 'Sat', SUNDAY: 'Sun' };
function displayTime(value: string): string { return value.slice(0, 5); }

export default function App() {
  const [state, setState] = useState<AuthState | null>(null);
  const [cache, setCache] = useState<SettingsCache | null>(null);
  const [query, setQuery] = useState('');
  const [filter, setFilter] = useState<'ALL' | 'HIGH' | 'MEDIUM' | 'SAFE'>('ALL');
  const [error, setError] = useState('');
  useEffect(() => {
    let active = true;
    const refresh = () => { void authState().then(async value => {
      const saved = await browser.storage.local.get('clemSettingsCache');
      if (active) {
        setState(value);
        setCache(value.session ? parseSettingsCache(saved.clemSettingsCache, value.session.user.id) : null);
        setError('');
      }
    }).catch(() => { if (active) setError('Could not read your local settings.'); }); };
    refresh(); browser.storage.onChanged.addListener(refresh);
    void authState().then(async value => {
      if (value.session && !await verifySession(value.session)) refresh();
    }).catch(() => undefined);
    void browser.runtime.sendMessage({ type: 'dashboard-sync' }).catch(() => undefined);
    return () => { active = false; browser.storage.onChanged.removeListener(refresh); };
  }, []);
  const sites = useMemo(() => {
    const merged = new Map<string, SiteSetting | (Omit<SiteSetting, 'source'> & { source: 'BROWSER_DEFAULT' })>(
      defaultSiteClasses().map(row => [row.site, { ...row, source: 'BROWSER_DEFAULT' as const }]));
    cache?.sites.forEach(row => merged.set(row.site, row));
    return [...merged.values()].filter(row => (filter === 'ALL' || row.riskLevel === filter)
      && row.site.includes(query.trim().toLowerCase())).sort((a, b) => a.site.localeCompare(b.site));
  }, [cache, filter, query]);
  return <main className="page"><header><div className="brand">◒ ClemenTime</div><span>Settings from your phone</span></header>
    {error && <p className="error" role="alert">{error}</p>}
    {!state && !error ? <p role="status">Opening settings…</p>
      : !state?.session ? <section className="notice"><h1>Connect your browser</h1>
        <p>Connect with Google and approve this extension on Android to see your settings.</p>
        <button onClick={() => { void browser.runtime.openOptionsPage(); }}>Open setup</button></section>
      : state.confirmation ? <section className="notice"><h1>Verify your phone key</h1>
        <p>Finish the fingerprint check in extension setup before private settings arrive.</p>
        <button onClick={() => { void browser.runtime.openOptionsPage(); }}>Open setup</button></section>
      : <><section className="intro"><span className="eyebrow">YOUR SETTINGS</span><h1>Your rules, wherever you browse</h1>
          <p>Chrome follows the choices you make on Android. Open ClemenTime on your phone to change them.</p></section>
          <section className="panel"><div className="section-head"><h2>Sleep, work, and goals</h2><span>Set on Android</span></div>
            {!cache ? <p>Open ClemenTime on Android while both devices are online to send your settings.</p>
              : <dl className="settings-grid"><div><dt>Bedtime</dt><dd>{cache.settings.bedtime ? displayTime(cache.settings.bedtime) : 'Not set'}</dd></div>
                <div><dt>Work hours</dt><dd>{cache.settings.work
                  ? `${displayTime(cache.settings.work.start)}–${displayTime(cache.settings.work.end)}` : 'Off'}</dd></div>
                {cache.settings.work && <div><dt>Work days</dt><dd>{cache.settings.work.days.map(day => dayLabels[day]).join(' · ')}</dd></div>}
                <div><dt>Personal goal</dt><dd>{cache.settings.goalActivity && cache.settings.goalSessionMinutes
                  ? `${cache.settings.goalActivity} · ${cache.settings.goalSessionMinutes} min/session` : 'Not set'}</dd></div>
                <div><dt>Browser pause prompts</dt><dd>{cache.nudgePolicy?.enabled ? 'On' : 'Off'}</dd></div></dl>}
            <p className="hint">To change your schedule, open Android → Settings → Sleep and work; edit your goal on Today. Android manages which browser patterns may prompt.</p></section>
          <section className="panel"><div className="section-head"><h2>Browser site classes</h2><span>Read-only</span></div>
            <p>These classes guide Chrome pattern detection. Your phone's choices take priority over built-in guesses.</p>
            <div className="controls"><label htmlFor="site-search">Find a site<input id="site-search" type="search"
              value={query} onChange={event => setQuery(event.target.value)} placeholder="Search by domain" /></label>
              <label htmlFor="risk-filter">Risk level<select id="risk-filter" value={filter}
                onChange={event => setFilter(event.target.value as typeof filter)}>
                <option value="ALL">All</option><option value="HIGH">Compulsive</option>
                <option value="MEDIUM">Sometimes</option><option value="SAFE">Fine</option></select></label></div>
            {cache?.partial && <p className="hint">Your phone has more site classes than fit in one encrypted update. User choices are sent first; open Android for the full list.</p>}
            {sites.length ? <ul className="sites">{sites.map(row => <li key={row.site}>
              <span><strong>{row.site}</strong><small>{row.source === 'USER' ? 'Chosen on Android'
                : row.source === 'DEFAULT' ? 'Phone’s first guess' : 'Browser default'} · {row.categoryCode.toLowerCase()}</small></span>
              <span className={`risk ${row.riskLevel.toLowerCase()}`}>{labels[row.riskLevel]}</span>
            </li>)}</ul> : <p>No sites match that search.</p>}
            <p className="hint">To change a class, open Android → Settings → Apps to watch. A new class appears here after phone sync.</p></section>
          {cache && <p className="sync">Phone data as of <time dateTime={cache.generatedAt}>{new Date(cache.generatedAt).toLocaleString()}</time>
            {' · '}Last received <time dateTime={cache.receivedAt}>{new Date(cache.receivedAt).toLocaleString()}</time></p>}
        </>}
  </main>;
}
