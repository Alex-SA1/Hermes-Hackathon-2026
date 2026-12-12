import { useEffect, useState } from 'react';
import { authState, verifySession, type AuthState } from '../../lib/auth';
import { parseDashboardCache, type BadgeProgress, type DashboardCache } from '../../lib/dashboard';

function BadgeCard({ badge, onOpen }: { badge: BadgeProgress; onOpen: () => void }) {
  const unlocked = badge.earnedAt !== null;
  return <button type="button" className={`badge-card ${unlocked ? `earned ${badge.kind.toLowerCase()}` : 'waiting'}`}
    onClick={onOpen} aria-label={`${badge.title}, ${unlocked ? 'discovered' : `${badge.count} of ${badge.target}`}. Open detail`}>
    <span className="badge-symbol" aria-hidden="true">{badge.symbol}</span>
    <strong>{badge.title}</strong>
    <span className="badge-progress">{unlocked ? 'Discovered' : `${badge.count} of ${badge.target}`}</span>
  </button>;
}

function BadgeGroup({ title, note, badges, onOpen }: {
  title: string; note?: string; badges: BadgeProgress[]; onOpen: (id: string) => void;
}) {
  return <section className="badge-section" aria-label={title}>
    <h2>{title}</h2>
    {note && <p className="section-note">{note}</p>}
    <div className="badge-grid">{badges.map(badge =>
      <BadgeCard key={badge.id} badge={badge} onOpen={() => onOpen(badge.id)} />)}</div>
  </section>;
}

function BadgeDetail({ badge, onBack }: { badge: BadgeProgress; onBack: () => void }) {
  const [flipped, setFlipped] = useState(false);
  const unlocked = badge.earnedAt !== null;
  return <article className="detail">
    <button type="button" className="back" onClick={onBack}>← All badges</button>
    <div className={`detail-hero ${unlocked ? badge.kind.toLowerCase() : 'waiting'}`}>
      <span className="detail-symbol" aria-hidden="true">{badge.symbol}</span>
      <h1>{badge.title}</h1>
      <p>{unlocked ? <>Discovered <time dateTime={badge.earnedAt!}>
        {new Date(badge.earnedAt!).toLocaleDateString()}</time></>
        : `Not discovered yet · ${badge.count} of ${badge.target}`}</p>
      {!unlocked && <label className="detail-progress">Progress
        <progress value={badge.count} max={badge.target} />
      </label>}
    </div>
    <section className="detail-copy">
      <h2>{flipped ? 'The bounce' : 'The moment'}</h2>
      <p>{flipped ? badge.meaning : badge.description}</p>
      <button type="button" className="primary" onClick={() => setFlipped(value => !value)}>
        {flipped ? 'See the moment' : 'Flip for the bounce'}
      </button>
      {!unlocked && <p className="gentle">Progress comes from moments recorded on your phone. A badge can wait; your wellbeing cannot be graded.</p>}
    </section>
  </article>;
}

export default function App() {
  const [state, setState] = useState<AuthState | null>(null);
  const [cache, setCache] = useState<DashboardCache | null>(null);
  const [selectedId, setSelectedId] = useState<string | null>(() => new URLSearchParams(location.search).get('badge'));
  const [error, setError] = useState<string | null>(null);

  useEffect(() => {
    let active = true;
    const refresh = () => { void authState().then(async value => {
      const saved = await browser.storage.local.get('clemDashboardSummary');
      if (active) {
        setState(value);
        setCache(value.session ? parseDashboardCache(saved.clemDashboardSummary, value.session.user.id) : null);
        setError(null);
      }
    }).catch(() => { if (active) setError('Could not read your local badge progress.'); }); };
    refresh();
    browser.storage.onChanged.addListener(refresh);
    void authState().then(async value => {
      if (value.session && !await verifySession(value.session)) refresh();
    }).catch(() => undefined);
    void browser.runtime.sendMessage({ type: 'dashboard-sync' }).catch(() => undefined);
    return () => { active = false; browser.storage.onChanged.removeListener(refresh); };
  }, []);

  useEffect(() => {
    const onHistory = () => setSelectedId(new URLSearchParams(location.search).get('badge'));
    window.addEventListener('popstate', onHistory);
    return () => window.removeEventListener('popstate', onHistory);
  }, []);

  const badges = cache?.summary.badges;
  const selected = badges?.find(badge => badge.id === selectedId);
  function openBadge(id: string) {
    setSelectedId(id);
    history.pushState({ badge: id }, '', `?badge=${encodeURIComponent(id)}`);
  }
  function backToCatalogue() {
    setSelectedId(null);
    history.replaceState(null, '', location.pathname);
  }

  return <main className="page">
    <header className="page-header"><div className="brand"><span aria-hidden="true">◒</span> ClemenTime</div>
      <span className="source">Your phone keeps the full story</span></header>
    {error && <p role="alert" className="error">{error}</p>}
    {!state && !error ? <p role="status">Finding your badges…</p>
      : !state?.session ? <section className="notice"><h1>Connect your browser</h1>
        <p>Sign in with Google and approve this extension on Android to see your badge progress.</p>
        <button type="button" className="primary" onClick={() => { void browser.runtime.openOptionsPage(); }}>Connect with Google</button>
      </section> : state.confirmation ? <section className="notice"><h1>Verify your phone key</h1>
        <p>Finish the key fingerprint check in extension setup before private badge updates can arrive.</p>
        <button type="button" className="primary" onClick={() => { void browser.runtime.openOptionsPage(); }}>Finish setup</button>
      </section> : badges === null || badges === undefined ? <section className="notice"><h1>Waiting for your badges</h1>
        <p>Open ClemenTime on Android while both devices are online. Your full catalogue will appear after the next encrypted sync.</p>
        {cache && <p>Last phone summary: <time dateTime={cache.generatedAt}>{new Date(cache.generatedAt).toLocaleString()}</time></p>}
      </section> : selected ? <BadgeDetail key={selected.id} badge={selected} onBack={backToCatalogue} />
        : <>
          <section className="intro"><span className="eyebrow">YOUR BADGES</span><h1>Moments worth noticing</h1>
            <p><strong>{badges.filter(badge => badge.earnedAt !== null).length} of {badges.length} discovered.</strong> A little celebration and a little reflection. No points, no perfect streaks.</p>
          </section>
          <BadgeGroup title="Choices worth celebrating" badges={badges.filter(badge => badge.kind === 'BOUNCE')}
            onOpen={openBadge} />
          <BadgeGroup title="Patterns worth noticing" note="These are clues, not grades."
            badges={badges.filter(badge => badge.kind === 'REFLECTION')} onOpen={openBadge} />
          <p className="sync-note">Phone data as of <time dateTime={cache!.generatedAt}>
            {new Date(cache!.generatedAt).toLocaleString()}</time> · Last synced <time dateTime={cache!.receivedAt}>
            {new Date(cache!.receivedAt).toLocaleString()}</time></p>
        </>}
  </main>;
}
