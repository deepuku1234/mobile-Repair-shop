import { useState } from 'react';
import { Link, useNavigate } from 'react-router-dom';
import { LogoMark } from '../components/Logo.jsx';
import { useShopInfo } from '../shopInfo.js';

export default function Login() {
  const navigate = useNavigate();
  const shop = useShopInfo();
  const [error, setError] = useState('');
  const [busy, setBusy] = useState(false);

  async function submit(ev) {
    ev.preventDefault();
    setBusy(true);
    setError('');
    try {
      const res = await fetch('/api/login', {
        method: 'POST',
        headers: { 'Content-Type': 'application/x-www-form-urlencoded' },
        body: new URLSearchParams(new FormData(ev.target)),
      });
      if (res.ok) {
        navigate('/staff');
      } else if (res.status === 429) {
        setError('Too many sign-in attempts. Please wait 15 minutes and try again.');
      } else {
        setError('Invalid username or password.');
      }
    } catch {
      setError('Cannot reach the server. Please try again.');
    } finally {
      setBusy(false);
    }
  }

  return (
    <div className="login-page">
      <main className="login-card">
        <LogoMark size={48} />
        <h1>{shop.name}</h1>
        <p className="muted">Staff sign in</p>
        {error && <p className="err" role="alert">{error}</p>}
        <form onSubmit={submit} className="stack">
          <label>Username
            <input name="username" autoComplete="username" required autoFocus />
          </label>
          <label>Password
            <input name="password" type="password" autoComplete="current-password" required />
          </label>
          <button type="submit" disabled={busy}>Sign in</button>
        </form>
        <p className="login-links">
          Customer? <Link to="/">Go to the website</Link>, <Link to="/book">book a repair</Link>
          {' '}or <Link to="/shop">buy or sell a phone</Link>.
        </p>
      </main>
    </div>
  );
}
