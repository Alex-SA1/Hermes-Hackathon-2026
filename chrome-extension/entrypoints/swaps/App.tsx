import { useEffect, useState } from 'react';
import { authState, verifySession, type AuthState } from '../../lib/auth';
import { visibleActions, type QueuedAction } from '../../lib/actions/queue';
import { parseSwapsCache, type SwapsCache } from '../../lib/swaps/contract';

type ActionResponse = { ok: true; id: string } | { ok: false; error: string };
function duration(minutes: number): string {
  return minutes < 60 ? `${minutes} min` : `${Math.floor(minutes / 60)}h ${String(minutes % 60).padStart(2, '0')}m`;
}
export default function App() {
  const [state, setState] = useState<AuthState | null>(null);
  const [cache, setCache] = useState<SwapsCache | null>(null);
  const [actions, setActions] = useState<QueuedAction[]>([]);
  const [activity, setActivity] = useState('');
  const [minutes, setMinutes] = useState('20');
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState('');
  const [notice, setNotice] = useState('');
  useEffect(() => {
    let active = true;
    const refresh = () => { void authState().then(async value => {
      const saved = await browser.storage.local.get('clemSwapsCache');
      const recent = value.session ? await visibleActions(value.session.user.id) : [];
      if (active) {
        setState(value); setActions(recent);
        setCache(value.session ? parseSwapsCache(saved.clemSwapsCache, value.session.user.id) : null);
      }
    }).catch(() => { if (active) setError('Could not read your local swaps view.'); }); };
    refresh(); browser.storage.onChanged.addListener(refresh);
    void authState().then(async value => {
      if (value.session && !await verifySession(value.session)) refresh();
    }).catch(() => undefined);
    void browser.runtime.sendMessage({ type: 'dashboard-sync' }).catch(() => undefined);
    return () => { active = false; browser.storage.onChanged.removeListener(refresh); };
  }, []);
  async function submit(event: React.FormEvent) {
    event.preventDefault(); if (busy) return;
    setBusy(true); setError(''); setNotice('');
    try {
      const result = await browser.runtime.sendMessage({ type: 'progress-action',
        action: { actionType: 'HABIT_SWAP', activity, minutes: Number(minutes) } }) as ActionResponse;
      if (!result?.ok) throw new Error(result?.error ?? 'Could not save your activity');
      setActivity(''); setMinutes('20');
      setNotice('Saved locally. Your phone will confirm it after encrypted sync.');
    } catch (cause) { setError(cause instanceof Error ? cause.message : 'Could not save your activity'); }
    finally { setBusy(false); }
  }
  const suggested = cache?.ideas.find(idea => idea.code === cache.suggestedCode);
  const waiting = actions.filter(action => action.actionType === 'HABIT_SWAP' && action.stage !== 'CONFIRMED');
  return <main className="page"><header><div className="brand">◒ ClemenTime</div><span>Swaps confirmed by your phone</span></header>
    {!state ? <p role="status">Finding your swaps…</p> : !state.session ? <section className="notice">
      <h1>Connect your browser</h1><p>Connect with Google and approve this extension on Android to see your swaps.</p>
      <button onClick={() => { void browser.runtime.openOptionsPage(); }}>Open setup</button></section>
      : state.confirmation ? <section className="notice"><h1>Verify your phone key</h1>
        <p>Finish the fingerprint check in extension setup before private swap updates arrive.</p>
        <button onClick={() => { void browser.runtime.openOptionsPage(); }}>Open setup</button></section>
        : <><section className="intro"><span className="eyebrow">SMALL CHOICES</span><h1>Make room for something else</h1>
          <p>Simple ideas and the activities you have completed, confirmed by Android.</p></section>
          <section className="panel"><h2>A small idea for right now</h2>
            {suggested ? <p className="suggestion">You have come back to <strong>{suggested.label.toLowerCase()}</strong> before. It might help again.</p>
              : <p className="suggestion">Try a small activity instead of scrolling. Your most completed quick swap will appear here.</p>}
            {cache?.goalActivity && <p className="goal">Your goal: <strong>{cache.goalActivity}</strong>
              {cache.goalSessionMinutes ? ` · ${duration(cache.goalSessionMinutes)} a session` : ''}</p>}
            <div className="ideas">{(cache?.ideas ?? []).map(idea => <article key={idea.code} className={idea.code === cache?.suggestedCode ? 'featured' : ''}>
              <strong>{idea.label}</strong><span>{idea.completions} {idea.completions === 1 ? 'time' : 'times'} completed on Android</span>
            </article>)}</div>
            {!cache && <p>Open ClemenTime on Android while both devices are online to send your quick swap ideas.</p>}
            <p className="hint">Quick swap completions are recorded on Android. Timed activities can be logged here.</p></section>
          <section className="panel"><h2>Log a timed activity</h2>
            <p>What did you do instead? Your phone will add it to reclaimed time and badge progress.</p>
            <form onSubmit={submit}><label htmlFor="activity">Activity</label>
              <input id="activity" value={activity} onChange={event => setActivity(event.target.value)}
                maxLength={120} required placeholder={cache?.goalActivity ?? 'e.g. guitar practice'} />
              <label htmlFor="minutes">Minutes</label><input id="minutes" type="number" min="1" max="240" step="1"
                value={minutes} onChange={event => setMinutes(event.target.value)} required />
              <button type="submit" disabled={busy}>{busy ? 'Saving…' : 'Save completed activity'}</button></form>
            {error && <p className="error" role="alert">{error}</p>}{notice && <p role="status">{notice}</p>}
            {waiting.length > 0 && <ul className="pending">{waiting.map(action => <li key={action.id}>
              <strong>{action.activity}</strong><span>{action.stage === 'DRAFT' ? 'Waiting to send' : 'Queued for Android sync'}</span>
            </li>)}</ul>}</section>
          <section className="panel"><h2>Phone-confirmed timed swaps</h2>
            {!cache ? <p>Open ClemenTime on Android to send your activity history.</p>
              : cache.history.length === 0 ? <p>No timed activities yet. A small choice is a good start.</p>
                : <ul className="history">{cache.history.map(item => <li key={item.id}>
                  <span><strong>{item.activity}</strong><small><time dateTime={item.occurredAt}>
                    {new Date(item.occurredAt).toLocaleString()}</time></small></span>
                  <span>{duration(item.minutes)}</span></li>)}</ul>}
            {cache && cache.historyTotal > cache.history.length && <p className="hint">Showing the latest {cache.history.length} of {cache.historyTotal} timed activities. Android keeps the full history.</p>}
          </section>
          {cache && <p className="sync">Phone data as of <time dateTime={cache.generatedAt}>{new Date(cache.generatedAt).toLocaleString()}</time>
            {' · '}Last received <time dateTime={cache.receivedAt}>{new Date(cache.receivedAt).toLocaleString()}</time></p>}
        </>}
  </main>;
}
