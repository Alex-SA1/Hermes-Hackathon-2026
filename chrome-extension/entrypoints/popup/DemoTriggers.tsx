import { useState } from 'react';
import type { DemoTrigger } from '../../lib/demo/triggers';

type DemoResponse = { ok: true; notificationShown: boolean } | { ok: false; error: string };

export default function DemoTriggers() {
  const [busy, setBusy] = useState(false);
  const [status, setStatus] = useState<string | null>(null);
  const [error, setError] = useState<string | null>(null);

  async function trigger(kind: DemoTrigger) {
    setBusy(true); setStatus(null); setError(null);
    try {
      const response = await browser.runtime.sendMessage({ type: 'demo-trigger', trigger: kind }) as DemoResponse;
      if (!response?.ok) throw new Error(response?.error ?? 'Could not queue the sample pattern');
      setStatus(response.notificationShown
        ? 'The browser pause opened. Your activity is queued for Android; tap Sync now on Today to see it there. A Chrome notification was also sent.'
        : 'The browser pause opened. Your activity is queued for Android; tap Sync now on Today to see it there.');
    } catch (failure) {
      setError(failure instanceof Error ? failure.message : 'Could not queue the sample pattern');
    } finally { setBusy(false); }
  }

  return <details className="card demo-triggers">
    <summary>Try a browser pause</summary>
    <p>Try the same pause used for browser patterns. Your choice and a marked demo activity sync to Android.</p>
    <button type="button" disabled={busy} onClick={() => { void trigger('LONG_BROWSE'); }}>
      Long Instagram visit
    </button>
    <button type="button" className="secondary" disabled={busy}
      onClick={() => { void trigger('BROWSER_SWITCHING'); }}>Rapid site switching</button>
    {status && <p role="status">{status}</p>}
    {error && <p role="alert" className="error">{error}</p>}
  </details>;
}
