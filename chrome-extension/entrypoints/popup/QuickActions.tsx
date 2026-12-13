import { useEffect, useState } from 'react';
import { visibleActions, type QueuedAction } from '../../lib/actions/queue';

type ActionResponse = { ok: true; id: string } | { ok: false; error: string };

export default function QuickActions({ accountId, goalActivity }: { accountId: string; goalActivity: string | null }) {
  const [actions, setActions] = useState<QueuedAction[]>([]);
  const [swapOpen, setSwapOpen] = useState(false);
  const [activity, setActivity] = useState('');
  const [minutes, setMinutes] = useState('20');
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState<string | null>(null);

  useEffect(() => {
    let active = true;
    const refresh = () => { void visibleActions(accountId).then(value => {
      if (active) setActions(value);
    }).catch(() => { if (active) setError('Could not read your saved actions.'); }); };
    refresh();
    const changed = (changes: Record<string, unknown>, area: string) => {
      if (area === 'local' && 'clemProgressActions' in changes) refresh();
    };
    browser.storage.onChanged.addListener(changed);
    return () => { active = false; browser.storage.onChanged.removeListener(changed); };
  }, [accountId]);

  async function submit(input: { actionType: 'URGE_RESISTED' } | {
    actionType: 'HABIT_SWAP'; activity: string; minutes: number;
  }) {
    setBusy(true); setError(null);
    try {
      const response = await browser.runtime.sendMessage({ type: 'progress-action', action: input }) as ActionResponse;
      if (!response?.ok) throw new Error(response?.error ?? 'Could not save this action');
      if (input.actionType === 'HABIT_SWAP') { setActivity(''); setSwapOpen(false); }
    } catch (failure) {
      setError(failure instanceof Error ? failure.message : 'Could not save this action');
    } finally { setBusy(false); }
  }

  return <section className="card quick-actions" aria-label="Log a choice">
    <h2>Log a choice</h2>
    <p className="supporting">A small pause or a meaningful swap counts when you choose it.</p>
    <div className="action-buttons">
      <button type="button" disabled={busy} onClick={() => { void submit({ actionType: 'URGE_RESISTED' }); }}>
        {busy ? 'Saving…' : 'I resisted an urge'}
      </button>
      <button type="button" className="secondary" disabled={busy} aria-expanded={swapOpen}
        onClick={() => setSwapOpen(value => !value)}>{swapOpen ? 'Close swap form' : 'Log a completed swap'}</button>
    </div>
    {swapOpen && <form className="swap-form" onSubmit={event => {
      event.preventDefault();
      void submit({ actionType: 'HABIT_SWAP', activity, minutes: Number(minutes) });
    }}>
      <label htmlFor="swap-activity">What did you do?</label>
      <input id="swap-activity" value={activity} onChange={event => setActivity(event.target.value)}
        maxLength={120} required placeholder={goalActivity ?? 'e.g. guitar practice'} />
      <label htmlFor="swap-minutes">How many minutes?</label>
      <input id="swap-minutes" type="number" min="1" max="240" step="1" required
        value={minutes} onChange={event => setMinutes(event.target.value)} />
      <button type="submit" disabled={busy}>Save completed swap</button>
    </form>}
    {error && <p role="alert" className="error">{error}</p>}
    {actions.length > 0 && <ul className="action-status">{actions.map(action =>
      <li key={action.id}><span>{action.actionType === 'URGE_RESISTED' ? 'Urge resisted'
        : `${action.activity} · ${action.minutes} min`}</span>
        <small>{action.stage === 'CONFIRMED' ? 'Confirmed by phone'
          : action.stage === 'AWAITING_PHONE' ? 'Queued for Android sync' : 'Waiting to send'}</small></li>)}</ul>}
    <p className="action-note">Open Today on Android and tap Sync now. Android records each choice, then sends a confirmed summary here.</p>
  </section>;
}
