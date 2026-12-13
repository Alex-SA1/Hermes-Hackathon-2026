import { useEffect, useState } from 'react';
import { authState, verifySession, type AuthState } from '../../lib/auth';
import { parseDashboardCache, type DashboardCache } from '../../lib/dashboard';
import QuickActions from './QuickActions';
import QuickCheckIn from './QuickCheckIn';
import DemoTriggers from './DemoTriggers';

function duration(minutes: number): string {
  if (minutes < 60) return `${minutes} min`;
  return `${Math.floor(minutes / 60)}h ${String(minutes % 60).padStart(2, '0')}m`;
}

function hourLabel(hour: number): string {
  return `${String(hour).padStart(2, '0')}:00`;
}

function Dashboard({ cache }: { cache: DashboardCache }) {
  const { summary } = cache;
  const maxPattern = Math.max(1, ...summary.trend.map(day => day.patterns));
  const goal = summary.goalActivity && summary.goalEquivalent !== null
    ? `Enough for ${summary.goalEquivalent} ${summary.goalActivity} ${summary.goalEquivalent === 1 ? 'session' : 'sessions'}`
    : 'Set a personal goal in the Android app.';
  return <>
    <section className="hero" aria-label="Time reclaimed this week">
      <span className="eyebrow">Time reclaimed · last 7 days</span>
      <strong className="hero-number">{duration(summary.reclaimedMinutes)}</strong>
      <p>{goal}</p>
    </section>
    <div className="stat-row">
      <section className="mini-card" aria-label="Urges resisted in the last seven days">
        <span className="eyebrow">Urges resisted</span>
        <strong>{summary.urgesResisted}</strong>
        <small>last 7 days</small>
      </section>
      <section className="mini-card mint" aria-label="Habit swaps in the last seven days">
        <span className="eyebrow">Habit swaps</span>
        <strong>{summary.swaps}</strong>
        <small>last 7 days</small>
      </section>
    </div>
    <QuickActions accountId={cache.accountId} goalActivity={summary.goalActivity} />
    <section className="card">
      <h2>Two-week pattern trend</h2>
      <p className="supporting">{summary.currentWeekPatterns} this week · {summary.previousWeekPatterns} last week</p>
      <div className="trend" role="img" aria-label={summary.trend.map(day =>
        `${day.date}: ${day.patterns} patterns`).join('; ')}>
        {summary.trend.map(day => <span key={day.date} className="trend-slot">
          <span className="trend-bar" style={{ height: `${Math.max(3, day.patterns / maxPattern * 45)}px` }} />
        </span>)}
      </div>
      <div className="trend-labels"><span>14 days ago</span><span>Today</span></div>
    </section>
    <section className="card">
      <h2>Tricky hours</h2>
      {summary.peakHours.length ? <ul className="hour-list">{summary.peakHours.map(item =>
        <li key={item.hour}><strong>{hourLabel(item.hour)}</strong><span>{item.patterns} {item.patterns === 1 ? 'pattern' : 'patterns'}</span></li>)}</ul>
        : <p className="supporting">No patterns recorded yet.</p>}
    </section>
    <section className="card">
      <h2>Swaps you chose</h2>
      {summary.recentSwaps.length ? <ul className="text-list">{summary.recentSwaps.map((swap, index) =>
        <li key={`${swap.date}-${index}`}><span>{swap.activity}</span><small>{duration(swap.minutes)} · {swap.date}</small></li>)}</ul>
        : <p className="supporting">Log a hobby or another meaningful activity on Android to see it here.</p>}
      <a className="badge-link" href={browser.runtime.getURL('/swaps.html')} target="_blank" rel="noopener noreferrer">
        See swap ideas and phone-confirmed history ↗</a>
    </section>
    <section className="card">
      <h2>Badge highlights</h2>
      <p className="supporting">{summary.unlockedBadgeCount} of {summary.badgeCount} discovered</p>
      {summary.badgeHighlights.length ? <ul className="badge-list">{summary.badgeHighlights.map(badge =>
        <li key={badge.id}><span aria-hidden="true">{badge.symbol}</span><span>{badge.title}</span></li>)}</ul>
        : <p className="supporting">Your discoveries will appear here.</p>}
      <a className="badge-link" href={browser.runtime.getURL('/badges.html')} target="_blank" rel="noopener noreferrer">
        View all badges and details <span aria-hidden="true">↗</span>
      </a>
    </section>
    <p className="sync-time">
      Last synced <time dateTime={cache.receivedAt}>{new Date(cache.receivedAt).toLocaleString()}</time><br />
      Phone data as of <time dateTime={cache.generatedAt}>{new Date(cache.generatedAt).toLocaleString()}</time>
    </p>
  </>;
}

export default function App() {
  const [state, setState] = useState<AuthState | null>(null);
  const [dashboard, setDashboard] = useState<DashboardCache | null>(null);
  const [error, setError] = useState<string | null>(null);

  useEffect(() => {
    let active = true;
    const refresh = () => { void authState().then(async value => {
      const saved = await browser.storage.local.get('clemDashboardSummary');
      if (active) {
        setState(value);
        setDashboard(value.session ? parseDashboardCache(saved.clemDashboardSummary, value.session.user.id) : null);
        setError(null);
      }
    }).catch(() => { if (active) setError('Could not read this extension’s local state.'); }); };
    refresh();
    browser.storage.onChanged.addListener(refresh);
    void authState().then(async value => {
      if (value.session && !await verifySession(value.session)) refresh();
    }).catch(() => undefined);
    void browser.runtime.sendMessage({ type: 'dashboard-sync' }).catch(() => undefined);
    return () => { active = false; browser.storage.onChanged.removeListener(refresh); };
  }, []);

  return <main className="popup">
    <div className="brand"><span className="fruit" aria-hidden="true">◒</span> ClemenTime</div>
    <h1>{state?.confirmation ? 'Verify your phone key' : state?.session ? 'Your time, at a glance'
      : state?.pairing ? 'Waiting for your phone' : 'Make room for what matters'}</h1>
    {state?.confirmation ? <p>Compare the phone key fingerprint in the extension setup with Android before encrypted sync starts.</p>
      : state?.session ? <>
        <DemoTriggers />
        {dashboard ? <Dashboard cache={dashboard} />
          : <section className="card empty"><h2>Waiting for your phone</h2>
            <p>Open ClemenTime on Android while both devices are online. Your first private summary will appear here after it syncs.</p></section>}
        {!dashboard && <QuickActions accountId={state.session.user.id} goalActivity={null} />}
        <QuickCheckIn accountId={state.session.user.id} />
        <a className="badge-link" href={browser.runtime.getURL('/settings.html')} target="_blank" rel="noopener noreferrer">
          View phone settings and site classes ↗</a>
      </> : state?.pairing ? <p>Compare code {state.pairing.verificationCode} on your phone before approving.</p>
        : <p>Connect this extension from your Android app to keep your devices under your control.</p>}
    {error && <p role="alert" className="error">{error}</p>}
    <button type="button" className="manage" onClick={() => { void browser.runtime.openOptionsPage(); }}>
      {state?.session ? 'Manage connection' : state?.pairing ? 'Continue pairing' : 'Connect with Google'}
    </button>
    {state?.session && <small className="privacy">Your phone is the source of truth. This view may be older while it is offline.</small>}
  </main>;
}
