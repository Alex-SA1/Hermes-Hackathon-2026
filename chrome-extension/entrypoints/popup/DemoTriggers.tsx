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
        ? 'Sample pause opened in a tab and queued for your phone. A Chrome notification was also sent.'
        : 'Sample pause opened in a tab and queued for your phone.');
    } catch (failure) {
      setError(failure instanceof Error ? failure.message : 'Could not queue the sample pattern');
    } finally { setBusy(false); }
  }

  return <details className="card demo-triggers">
    <summary>Live demo</summary>
    <p>Send a marked sample pattern to your Android account and show a browser pause.</p>
    <button type="button" disabled={busy} onClick={() => { void trigger('LONG_BROWSE'); }}>
      Sample Instagram browse
    </button>
    <button type="button" className="secondary" disabled={busy}
      onClick={() => { void trigger('BROWSER_SWITCHING'); }}>Sample rapid site switching</button>
    {status && <p role="status">{status}</p>}
    {error && <p role="alert" className="error">{error}</p>}
  </details>;
}
