import { useEffect, useState } from 'react';
import { authState, verifySession, type AuthState } from '../../lib/auth';
import { type ReflectionCache } from '../../lib/reflection/contract';
import { REFLECTION_CACHE, visibleReflections } from '../../lib/reflection/queue';

type Pending = Awaited<ReturnType<typeof visibleReflections>>;
function localDate(): string {
  const now = new Date();
  return `${now.getFullYear()}-${String(now.getMonth() + 1).padStart(2, '0')}-${String(now.getDate()).padStart(2, '0')}`;
}
const contexts: Record<string, string> = { ALONE: 'Alone', FRIENDS: 'With friends', WORK: 'At work', HOBBY: 'Doing a hobby' };
const moods: Record<string, string> = { AWFUL: 'Awful', MEH: 'Meh', OKAY: 'Okay', GOOD: 'Good' };
export default function App() {
  const [state, setState] = useState<AuthState | null>(null);
  const [cache, setCache] = useState<ReflectionCache | null>(null);
  const [pending, setPending] = useState<Pending>([]);
  const [body, setBody] = useState('');
  const [isPrivate, setIsPrivate] = useState(true);
  const [saving, setSaving] = useState(false);
  const [retrying, setRetrying] = useState(false);
  const [error, setError] = useState('');
  const [notice, setNotice] = useState('');
  useEffect(() => {
    let active = true;
    const refresh = () => { void authState().then(async value => {
      const saved = await browser.storage.local.get(REFLECTION_CACHE);
      const candidate = saved[REFLECTION_CACHE] as ReflectionCache | undefined;
      const queued = value.session ? await visibleReflections(value.session.user.id) : [];
      if (active) {
        setState(value); setPending(queued);
        setCache(value.session && candidate?.accountId === value.session.user.id ? candidate : null);
      }
    }).catch(() => { if (active) setError('Could not read your local journal.'); }); };
    refresh(); browser.storage.onChanged.addListener(refresh);
    void authState().then(async value => {
      if (value.session && !await verifySession(value.session)) refresh();
    }).catch(() => undefined);
    void browser.runtime.sendMessage({ type: 'dashboard-sync' }).catch(() => undefined);
    return () => { active = false; browser.storage.onChanged.removeListener(refresh); };
  }, []);
  async function submit(event: React.FormEvent) {
    event.preventDefault(); if (!body.trim() || saving) return;
    setSaving(true); setError(''); setNotice('');
    try {
      const response = await browser.runtime.sendMessage({ type: 'reflection-write',
        reflection: { recordType: 'JOURNAL', entryDate: localDate(), body: body.trim(), isPrivate } }) as { ok: boolean; error?: string };
      if (!response.ok) throw new Error(response.error || 'Could not save your entry');
      setBody(''); setIsPrivate(true); setNotice('Entry saved in Chrome. Delivery status is shown below.');
    } catch (cause) { setError(cause instanceof Error ? cause.message : 'Could not save your entry'); }
    finally { setSaving(false); }
  }
  async function retry() {
    setRetrying(true); setError(''); setNotice('');
    try {
      const response = await browser.runtime.sendMessage({ type: 'reflection-retry' }) as { ok: boolean; error?: string };
      if (!response?.ok) throw new Error(response?.error || 'Could not send your saved reflections');
      setNotice('Encrypted items sent. Tap Sync now on Android Today, then reopen this page for confirmation.');
    } catch (cause) { setError(cause instanceof Error ? cause.message : 'Could not send your saved reflections'); }
    finally { setRetrying(false); }
  }
  const localEntries = pending.filter(item => item.payload.recordType === 'JOURNAL'
    && !cache?.entries.some(entry => entry.id === item.payload.id));
  const localCheckIns = pending.filter(item => item.payload.recordType === 'CHECK_IN'
    && !cache?.checkIns.some(checkIn => checkIn.id === item.payload.id));
  const unsynced = pending.filter(item => item.stage !== 'CONFIRMED' && item.payload.recordType !== 'NUDGE_RESPONSE');
  return <main className="page"><header><div className="brand">◒ ClemenTime</div><span>Private reflections, led by your phone</span></header>
    {!state ? <p>Opening your journal…</p> : !state.session ? <section className="notice"><h1>Connect your browser</h1>
      <p>Connect with Google and approve this extension on Android to write reflections.</p>
      <button onClick={() => { void browser.runtime.openOptionsPage(); }}>Open setup</button></section>
      : state.confirmation ? <section className="notice"><h1>Verify your phone key</h1>
        <p>Complete the fingerprint check in extension setup before private sync starts.</p>
        <button onClick={() => { void browser.runtime.openOptionsPage(); }}>Open setup</button></section>
        : <><section className="intro"><span className="eyebrow">YOUR JOURNAL</span><h1>A place to pause</h1>
          <p>Write a thought here. Android keeps the full editable history; Chrome shows the latest ten entries.</p></section>
          <section className="panel"><h2>Write a new entry</h2><form onSubmit={submit}>
            <label htmlFor="body">What is on your mind today?</label>
            <textarea id="body" value={body} onChange={event => setBody(event.target.value)} maxLength={8000} rows={7} required />
            <label className="toggle"><input type="checkbox" checked={isPrivate}
              onChange={event => setIsPrivate(event.target.checked)} /> Keep private on Android</label>
            <p className="hint">Private entries stay out of shared reports. All entries use encrypted device sync.</p>
            <button type="submit" disabled={saving || !body.trim()}>{saving ? 'Saving…' : 'Save entry'}</button>
          </form>{error && <p className="error" role="alert">{error}</p>}{notice && <p role="status">{notice}</p>}</section>
          {unsynced.length > 0 && <section className="panel"><h2>Sync status</h2>
            <ul>{unsynced.map(item => <li key={item.payload.id}>
              {item.payload.recordType === 'JOURNAL' ? 'Journal entry' : 'Check-in'} · {item.stage === 'DRAFT'
                ? 'Saved in Chrome; not sent to Android' : 'Encrypted; waiting for Android sync'}
            </li>)}</ul><button type="button" disabled={retrying} onClick={() => { void retry(); }}>
              {retrying ? 'Retrying…' : 'Retry sending'}</button></section>}
          <section className="panel"><h2>Recent entries</h2>{localEntries.length === 0 && !cache ? <p>Open ClemenTime on Android to send your private journal view.</p>
            : localEntries.length === 0 && cache?.entries.length === 0 ? <p>No journal entries yet.</p> : <div className="entries">{localEntries.map(item => item.payload.recordType === 'JOURNAL' ?
              <article key={item.payload.id}><div className="entry-meta"><time dateTime={item.payload.entryDate}>{item.payload.entryDate}</time>
                <span>{item.stage === 'CONFIRMED' ? 'Saved on Android' : 'Saved in Chrome'}</span></div>
                <p>{item.payload.body}</p></article> : null)}{cache?.entries.map(entry =>
              <article key={entry.id}><div className="entry-meta"><time dateTime={entry.entryDate}>{entry.entryDate}</time>
                <span>{entry.isPrivate ? 'Private' : 'Shareable'}</span></div><p>{entry.body}</p>
                {entry.truncated && <small>Open Android to read the complete entry.</small>}</article>)}</div>}</section>
          <section className="panel"><h2>Recent check-ins</h2>{localCheckIns.length === 0 && (!cache || cache.checkIns.length === 0)
            ? <p>Your check-ins will appear here after you save one.</p> : <ul>{localCheckIns.map(item => item.payload.recordType === 'CHECK_IN' ?
              <li key={item.payload.id}><time dateTime={item.payload.occurredAt}>{new Date(item.payload.occurredAt).toLocaleString()}</time>
                {' · '}{contexts[item.payload.contextCode]} · {moods[item.payload.moodCode]}
                {' · '}{item.stage === 'CONFIRMED' ? 'Saved on Android' : 'Saved in Chrome'}</li> : null)}{cache?.checkIns.map(item =>
              <li key={item.id}><time dateTime={item.occurredAt}>{new Date(item.occurredAt).toLocaleString()}</time>
                {' · '}{item.contextCode ? contexts[item.contextCode] : ''}{item.moodCode ? ` · ${moods[item.moodCode]}` : ''}</li>)}</ul>}</section>
          {cache && <p className="sync">Phone data as of {new Date(cache.generatedAt).toLocaleString()} · Last received {new Date(cache.receivedAt).toLocaleString()}</p>}
        </>}
  </main>;
}
