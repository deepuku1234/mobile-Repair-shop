import { useState } from 'react';
import { api, send } from '../api.js';
import { useFlash } from '../Flash.jsx';

const EMPTY = { currentPassword: '', newPassword: '', confirm: '' };

export default function Account({ me }) {
  const { say, guard } = useFlash();
  const [form, setForm] = useState(EMPTY);

  const set = field => ev => setForm(f => ({ ...f, [field]: ev.target.value }));

  function submit(ev) {
    ev.preventDefault();
    if (form.newPassword !== form.confirm) {
      say('The new password and its confirmation do not match.', false);
      return;
    }
    guard(async () => {
      await api('/api/me/password', send('POST', {
        currentPassword: form.currentPassword,
        newPassword: form.newPassword,
      }));
      say('Password changed.');
      setForm(EMPTY);
    });
  }

  return (
    <section className="card" aria-label="My account">
      <h2>My account</h2>
      <p>Signed in as <strong>{me.username}</strong> ({me.role}).</p>
      <form className="grid" onSubmit={submit}>
        <label>Current password
          <input type="password" value={form.currentPassword} onChange={set('currentPassword')}
            required autoComplete="current-password" />
        </label>
        <label>New password (8+ characters)
          <input type="password" value={form.newPassword} onChange={set('newPassword')}
            required minLength={8} maxLength={72} autoComplete="new-password" />
        </label>
        <label>Repeat new password
          <input type="password" value={form.confirm} onChange={set('confirm')}
            required minLength={8} maxLength={72} autoComplete="new-password" />
        </label>
        <div className="actions"><button type="submit">Change password</button></div>
      </form>
    </section>
  );
}
