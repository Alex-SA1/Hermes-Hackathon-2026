import { useEffect, useState } from 'react';
import { authState, checkPairing, confirmRelayKey, discardPairing, signOut, startPairing, verifySession, type AuthState } from '../../lib/auth';

export default function App() {
  const [state, setState] = useState<AuthState | null>(null);
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState<string | null>(null);

  useEffect(() => {
    let active = true;
    void authState().then(async saved => {
      if (saved.session && !await verifySession(saved.session)) saved = { pairing: null, session: null };
      if (active) setState(saved);
    }).catch(() => { if (active) setError('Could not load this extension’s connection.'); });
    return () => { active = false; };
  }, []);

  useEffect(() => {
    if (!state?.pairing) return;
    let active = true;
    let checking = false;
    const check = async () => {
      if (checking) return;
      checking = true;
      try {
        const next = await checkPairing(state.pairing!);
        if (active) { setState(next); setError(null); }
      } catch (failure) {
        if (active) setError(failure instanceof Error ? failure.message : 'Could not check the pairing.');
      } finally { checking = false; }
    };
    void check();
    const timer = window.setInterval(() => { void check(); }, 3000);
    return () => { active = false; window.clearInterval(timer); };
  }, [state?.pairing?.pairingId]);

  async function begin() {
    setBusy(true); setError(null);
    try { setState({ pairing: await startPairing(), session: null }); }
    catch (failure) { setError(failure instanceof Error ? failure.message : 'Could not start pairing.'); }
    finally { setBusy(false); }
  }

  async function reset() {
    await discardPairing();
    setState({ pairing: null, session: null });
    setError(null);
  }

  async function disconnect() {
    if (!state?.session) return;
    setBusy(true); setError(null);
    try { await signOut(state.session); setState({ pairing: null, session: null }); }
    catch (failure) { setError(failure instanceof Error ? failure.message : 'Could not sign out.'); }
    finally { setBusy(false); }
  }

  async function confirmPhoneKey() {
    await confirmRelayKey();
    setState(current => current ? { ...current, confirmation: null } : current);
  }

  return <main className="page">
    <div className="brand">◒ ClemenTime</div>
    <h1>Connect this browser</h1>
    <p>Sign in with the same Google account you use on Android. Your phone must approve this extension before it receives a ClemenTime session.</p>
    {error && <p role="alert" className="error">{error}</p>}
    {!state && !error && <p role="status">Loading connection…</p>}
    {state?.session && state.confirmation ? <section className="card">
      <h2>Verify your phone's key</h2>
      <p>After approving on Android, compare this fingerprint with the one shown under Account and devices. Encrypted sync stays paused until you confirm.</p>
      <div className="code" aria-label={`Phone key fingerprint ${state.confirmation.phoneKeyFingerprint}`}>
        {state.confirmation.phoneKeyFingerprint}
      </div>
      <button type="button" onClick={() => { void confirmPhoneKey(); }}>Fingerprint matches my phone</button>
    </section> : state?.session ? <section className="card">
      <h2>Connected</h2>
      <p>{state.session.user.displayName} · Chrome extension</p>
      <p>Tab, focus, and idle activity can create browser pattern events. Only encrypted events leave this browser, and Android keeps your readable history.</p>
      <p>You can remove this device in Android under Account and devices.</p>
      <a className="settings-link" href={browser.runtime.getURL('/settings.html')} target="_blank" rel="noopener noreferrer">
        View phone settings and browser site classes ↗</a>
      <button type="button" disabled={busy} onClick={() => { void disconnect(); }}>Sign out of extension</button>
    </section> : state?.pairing ? <section className="card">
      <h2>Approve on your phone</h2>
      <p>Open ClemenTime on Android → Settings → Account and devices → Refresh. Compare the code on both screens.</p>
      <div className="code" aria-label={`Pairing code ${state.pairing.verificationCode}`}>{state.pairing.verificationCode}</div>
      <p>Key fingerprint: <strong>{state.pairing.keyFingerprint}</strong>. Approve only if both values match on Android.</p>
      <p>Expires {new Date(state.pairing.expiresAt).toLocaleTimeString()} · Checking for approval automatically.</p>
      <button type="button" className="secondary" onClick={() => { void reset(); }}>Start again</button>
    </section> : state && <section className="card">
      <h2>Step 1: Google sign-in</h2>
      <p>Use your existing Android account. You will approve this browser in step 2.</p>
      <button type="button" disabled={busy} onClick={() => { void begin(); }}>
        {busy ? 'Connecting…' : 'Continue with Google'}
      </button>
    </section>}
    <p className="privacy">Your phone remains the control plane. You can revoke this browser at any time.</p>
  </main>;
}
