import { useEffect, useState } from 'react';
import { visibleReflections } from '../../lib/reflection/queue';

const contexts = [['ALONE', 'Alone'], ['FRIENDS', 'With friends'], ['WORK', 'At work'], ['HOBBY', 'A hobby']];
const moods = [['AWFUL', 'Awful'], ['MEH', 'Meh'], ['OKAY', 'Okay'], ['GOOD', 'Good']];

export default function QuickCheckIn({ accountId }: { accountId: string }) {
  const [contextCode, setContextCode] = useState('');
  const [moodCode, setMoodCode] = useState('');
  const [pending, setPending] = useState(false);
  const [status, setStatus] = useState('');
  const [latest, setLatest] = useState('');
  useEffect(() => {
    let active = true;
    const refresh = () => { void visibleReflections(accountId).then(items => {
      if (active) {
        const checkIn = items.find(item => item.payload.recordType === 'CHECK_IN');
        setLatest(checkIn ? checkIn.stage === 'CONFIRMED' ? 'Saved on your phone'
          : checkIn.stage === 'DRAFT' ? 'Saved in Chrome; open Journal to retry sending'
            : 'Encrypted; waiting for Android sync' : '');
      }
    }).catch(() => undefined); };
    refresh();
    browser.storage.onChanged.addListener(refresh);
    return () => { active = false; browser.storage.onChanged.removeListener(refresh); };
  }, [accountId]);
  async function submit(event: React.FormEvent) {
    event.preventDefault();
    if (!contextCode || !moodCode || pending) return;
    setPending(true); setStatus('');
    try {
      const response = await browser.runtime.sendMessage({ type: 'reflection-write',
        reflection: { recordType: 'CHECK_IN', contextCode, moodCode } }) as { ok: boolean; error?: string };
      if (!response.ok) throw new Error(response.error || 'Could not save your check-in');
      setContextCode(''); setMoodCode(''); setStatus('');
    } catch (error) { setStatus(error instanceof Error ? error.message : 'Could not save your check-in'); }
    finally { setPending(false); }
  }
  return <section className="card quick-check-in"><h2>Quick check-in</h2>
    <p className="supporting">Pause for a moment. How are you doing?</p>
    <form onSubmit={submit}>
      <label>What are you doing?
        <select value={contextCode} onChange={event => setContextCode(event.target.value)} required>
          <option value="">Choose one</option>{contexts.map(([code, label]) => <option key={code} value={code}>{label}</option>)}
        </select>
      </label>
      <label>How do you feel?
        <select value={moodCode} onChange={event => setMoodCode(event.target.value)} required>
          <option value="">Choose one</option>{moods.map(([code, label]) => <option key={code} value={code}>{label}</option>)}
        </select>
      </label>
      <button disabled={pending || !contextCode || !moodCode} type="submit">Save check-in</button>
    </form>
    {(status || latest) && <p className="check-in-status" role="status">{status || latest}</p>}
    <a className="badge-link" href={browser.runtime.getURL('/journal.html')} target="_blank" rel="noopener noreferrer">
      Open your journal ↗</a>
  </section>;
}
