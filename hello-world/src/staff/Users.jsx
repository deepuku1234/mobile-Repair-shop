import { useCallback, useEffect, useState } from 'react';
import { api, send } from '../api.js';
import { useFlash } from '../Flash.jsx';

const EMPTY = { username: '', password: '', role: 'TECHNICIAN' };

export default function Users({ me }) {
  const { say, guard } = useFlash();
  const [users, setUsers] = useState([]);
  const [form, setForm] = useState(EMPTY);

  const load = useCallback(() => guard(async () => setUsers(await api('/api/users'))), [guard]);
  useEffect(() => { load(); }, [load]);

  const set = field => ev => setForm(f => ({ ...f, [field]: ev.target.value }));

  function submit(ev) {
    ev.preventDefault();
    guard(async () => {
      await api('/api/users', send('POST', form));
      say('User created.');
      setForm(EMPTY);
      await load();
    });
  }

  function remove(id) {
    if (!window.confirm('Delete this user?')) return;
    guard(async () => {
      await api(`/api/users/${id}`, { method: 'DELETE' });
      say('User deleted.');
      await load();
    });
  }

  return (
    <>
      <section className="card" aria-label="Add user">
        <h2>Add user</h2>
        <form className="grid" onSubmit={submit}>
          <label>Username
            <input value={form.username} onChange={set('username')} required minLength={3} maxLength={50} autoComplete="off" />
          </label>
          <label>Password (8+ characters)
            <input type="password" value={form.password} onChange={set('password')} required minLength={8} maxLength={72} autoComplete="new-password" />
          </label>
          <label>Role
            <select value={form.role} onChange={set('role')}>
              <option>TECHNICIAN</option><option>FRONTDESK</option><option>ADMIN</option>
            </select>
          </label>
          <div className="actions"><button type="submit">Create user</button></div>
        </form>
      </section>

      <section className="card" aria-label="Users">
        <h2>Users</h2>
        <table>
          <thead><tr><th>Username</th><th>Role</th><th>Actions</th></tr></thead>
          <tbody>
            {users.map(u => (
              <tr key={u.id}>
                <td>{u.username}</td><td>{u.role}</td>
                <td>{u.username !== me.username && <button className="small danger" onClick={() => remove(u.id)}>Delete</button>}</td>
              </tr>
            ))}
          </tbody>
        </table>
      </section>
    </>
  );
}
