import { useCallback, useEffect, useRef, useState } from 'react';
import { api, send } from '../api.js';
import { useFlash } from '../Flash.jsx';
import { localDate } from '../format.js';
import { scrollToTop } from '../scroll.js';
import { useShopInfo } from '../shopInfo.js';
import FormDialog from '../components/FormDialog.jsx';
import CustomerWhatsApp from './CustomerWhatsApp.jsx';

export default function Customers() {
  const { say, guard } = useFlash();
  const [q, setQ] = useState('');
  const [list, setList] = useState([]);
  const [history, setHistory] = useState(null); // { name, jobs }
  const [editing, setEditing] = useState(null); // customer the edit form is open for
  const shop = useShopInfo();
  const historyRef = useRef(null);

  // The history opens below the (possibly long) customer list, so bring it into view.
  useEffect(() => { if (history) scrollToTop(historyRef.current); }, [history]);

  const load = useCallback(() => guard(async () => {
    setList(await api(`/api/customers?q=${encodeURIComponent(q)}`));
  }), [guard, q]);

  useEffect(() => {
    const t = setTimeout(load, 200);
    return () => clearTimeout(t);
  }, [load]);

  function showHistory(c) {
    guard(async () => {
      const jobs = await api(`/api/repairs?customerId=${c.id}`);
      setHistory({ name: c.name, jobs });
    });
  }

  async function saveCustomer(c, v) {
    await api(`/api/customers/${c.id}`, send('PUT', { name: v.name, email: v.email }));
    say('Customer updated.');
    await guard(load);
  }

  return (
    <>
      <section className="card" aria-label="Customers">
        <h2>Customers</h2>
        <div className="filters">
          <input type="search" value={q} onChange={ev => setQ(ev.target.value)}
            placeholder="Search name, phone, email" aria-label="Search customers" />
        </div>
        <table>
          <thead><tr><th>Name</th><th>Phone</th><th>Email</th><th>Jobs</th><th>Actions</th></tr></thead>
          <tbody>
            {list.map(c => (
              <tr key={c.id}>
                <td>{c.name}</td><td>{c.phone}</td><td>{c.email}</td><td>{c.jobCount}</td>
                <td>
                  <div className="row-actions">
                    <button className="small" onClick={() => showHistory(c)}>History</button>
                    <button className="small secondary" onClick={() => setEditing(c)}>Edit</button>
                    <CustomerWhatsApp phone={c.phone} text={`Hi ${c.name}, this is ${shop.name}.`} />
                  </div>
                </td>
              </tr>
            ))}
            {list.length === 0 && <tr><td colSpan="5">No customers yet.</td></tr>}
          </tbody>
        </table>
      </section>

      {editing && (
        <FormDialog title="Edit customer" intro={`Phone: ${editing.phone}`}
          onSubmit={v => saveCustomer(editing, v)} onClose={() => setEditing(null)}>
          <label>Name
            <input name="name" required maxLength={100} defaultValue={editing.name} autoFocus />
          </label>
          <label>Email (optional)
            <input name="email" type="email" maxLength={120} defaultValue={editing.email ?? ''} />
          </label>
        </FormDialog>
      )}

      {history && (
        <section className="card" aria-label="Customer history" ref={historyRef}>
          <h2>Repair history for {history.name}</h2>
          <table>
            <thead><tr><th>ID</th><th>Device</th><th>Issue</th><th>Status</th><th>Date</th></tr></thead>
            <tbody>
              {history.jobs.map(j => (
                <tr key={j.id}>
                  <td>{j.id}</td><td>{j.deviceBrand} {j.deviceModel}</td><td>{j.issue}</td>
                  <td>{j.status}</td><td>{localDate(j.createdAt)}</td>
                </tr>
              ))}
              {history.jobs.length === 0 && <tr><td colSpan="5">No jobs.</td></tr>}
            </tbody>
          </table>
          <button type="button" className="secondary small" onClick={() => setHistory(null)}>Close</button>
        </section>
      )}
    </>
  );
}
