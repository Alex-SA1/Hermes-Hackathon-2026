import { useEffect, useState } from 'react';
import { authState, type AuthState } from '../../lib/auth';

export default function App() {
  const [state, setState] = useState<AuthState | null>(null);
  const [error, setError] = useState<string | null>(null);

  useEffect(() => {
    let active = true;
    const refresh = () => { void authState().then(value => {
      if (active) setState(value);
    }).catch(() => { if (active) setError('Could not read this extension’s local state.'); }); };
    refresh();
    browser.storage.onChanged.addListener(refresh);
    return () => { active = false; browser.storage.onChanged.removeListener(refresh); };
  }, []);

  return <main className="popup">
    <div className="brand"><span className="fruit" aria-hidden="true">◒</span> ClemenTime</div>
    <h1>{state?.confirmation ? 'Verify your phone key' : state?.session ? 'Your browser is connected' : state?.pairing ? 'Waiting for your phone' : 'Make room for what matters'}</h1>
    <p>{state?.confirmation
      ? 'Compare the phone key fingerprint in the extension setup with Android before encrypted sync starts.'
      : state?.session
      ? `Connected as ${state.session.user.displayName}. Your activity stays in this browser until encrypted sync is enabled.`
      : state?.pairing
        ? `Compare code ${state.pairing.verificationCode} on your phone before approving.`
        : 'Connect this extension from your Android app to keep your devices under your control.'}</p>
    {error && <p role="alert" className="error">{error}</p>}
    <button type="button" onClick={() => { void browser.runtime.openOptionsPage(); }}>
      {state?.session ? 'Manage connection' : state?.pairing ? 'Continue pairing' : 'Connect with Google'}
    </button>
    <small>Browser insights will appear here after the next feature is enabled.</small>
  </main>;
}
