import { useEffect, useState } from 'react';
import { visibleNudge } from '../../lib/nudges/queue';
import type { NudgeChoice } from '../../lib/nudges/contract';

type View = Awaited<ReturnType<typeof visibleNudge>>;
export default function App() {
  const eventId = new URLSearchParams(location.search).get('event') ?? '';
  const [view, setView] = useState<View>(null);
  const [loading, setLoading] = useState(true);
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState('');
  useEffect(() => {
    let active = true;
    const refresh = () => { void visibleNudge(eventId).then(value => {
      if (active) { setView(value); setLoading(false); }
    }).catch(() => { if (active) { setLoading(false); setError('Could not load this pause.'); } }); };
    refresh(); browser.storage.onChanged.addListener(refresh);
    return () => { active = false; browser.storage.onChanged.removeListener(refresh); };
  }, [eventId]);
  async function choose(choice: NudgeChoice) {
    if (busy) return;
    setBusy(true); setError('');
    try {
      const response = await browser.runtime.sendMessage({ type: 'nudge-choice', eventId, choice }) as {
        ok: boolean; error?: string };
      if (!response.ok) throw new Error(response.error || 'Could not save your choice');
    } catch (cause) { setError(cause instanceof Error ? cause.message : 'Could not save your choice'); }
    finally { setBusy(false); }
  }
  return <main className="page"><div className="brand">◒ ClemenTime</div>
    {loading ? <p role="status">Opening your pause…</p> : !view ? <section className="card">
      <h1>This pause has passed</h1><p>Your phone still keeps any pattern already recorded.</p></section>
      : <section className="card"><span className="eyebrow">{view.ticket.isDemo ? 'SAMPLE PAUSE' : 'A MOMENT TO CHOOSE'}</span>
        <h1>{view.ticket.choice === 'TAKE_BREAK' ? 'A little room to breathe' : 'You get to choose what happens next'}</h1>
        <p>{view.ticket.isDemo
          ? view.ticket.patternCode === 'LONG_BROWSE'
            ? 'Imagine you have been browsing Instagram for a while. Would a pause help?'
            : 'Imagine you have been switching sites quickly. Would a pause help?'
          : view.ticket.patternCode === 'LONG_BROWSE'
          ? `You have spent a while on ${view.ticket.site}. Is this where you want your time to go?`
          : 'You have moved between sites quickly. A moment of space can help you decide what comes next.'}</p>
        {!view.ticket.choice ? <div className="actions">
          <button type="button" disabled={busy} onClick={() => { void choose('TAKE_BREAK'); }}>Take a break</button>
          <button type="button" className="secondary" disabled={busy}
            onClick={() => { void choose('CONTINUE'); }}>Continue intentionally</button>
        </div> : <><p className="breath">{view.ticket.choice === 'TAKE_BREAK'
          ? 'Unclench your shoulders. Take one slow breath. Choose something that matters to you next.'
          : 'You can return with a purpose. If that changes, you can step away at any time.'}</p>
          <p className="status" role="status">{view.status}</p>
          <a className="journal" href={browser.runtime.getURL('/swaps.html')}>Explore a small swap ↗</a><br />
          <a className="journal" href={browser.runtime.getURL('/journal.html')}>Write a thought in your journal ↗</a></>}
        {error && <p className="error" role="alert">{error}</p>}
        <p className="footnote">This is a gentle prompt. It does not block the site. Your choice syncs privately to Android.</p>
      </section>}
  </main>;
}
