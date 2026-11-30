import { useCallback, useEffect, useState } from 'react';
import { api, send } from '../api.js';
import { useFlash } from '../Flash.jsx';
import { can, localDate } from '../format.js';
import { useShopInfo } from '../shopInfo.js';
import CustomerWhatsApp from './CustomerWhatsApp.jsx';

const STATUSES = ['NEW', 'CONTACTED', 'CLOSED'];

/** Customers who want to buy a listed phone. */
export default function Enquiries({ me }) {
  const { say, guard } = useFlash();
  const [status, setStatus] = useState('NEW');
  const [list, setList] = useState([]);

  const load = useCallback(() => guard(async () => {
    setList(await api(`/api/buy-enquiries?status=${encodeURIComponent(status)}`));
  }), [guard, status]);

  useEffect(() => { load(); }, [load]);

  const manage = can(me, 'ADMIN', 'FRONTDESK');
  const shop = useShopInfo();

  function change(id, value) {
    guard(async () => {
      await api(`/api/buy-enquiries/${id}/status`, send('PATCH', { status: value }));
      say('Enquiry updated.');
      await load();
    });
  }

  return (
    <section className="card" aria-label="Buy enquiries">
      <h2>Customers wanting to buy</h2>
      <div className="filters">
        <select value={status} onChange={ev => setStatus(ev.target.value)} aria-label="Filter enquiries">
          <option value="">All</option>
          {STATUSES.map(s => <option key={s}>{s}</option>)}
        </select>
      </div>
      <table>
        <thead>
          <tr><th>#</th><th>Phone</th><th>Customer</th><th>Contact</th><th>Message</th><th>Date</th><th>Status</th></tr>
        </thead>
        <tbody>
          {list.map(e => (
            <tr key={e.id}>
              <td>{e.id}</td>
              <td>{e.phoneTitle} <small>(#{e.usedPhoneId})</small></td>
              <td>{e.name}</td>
              <td>
                {e.phone}
                <div className="row-actions">
                  <CustomerWhatsApp phone={e.phone}
                    text={`Hi ${e.name}, this is ${shop.name}. Thanks for asking about the ${e.phoneTitle} (ref #${e.usedPhoneId}). When would you like to come and see it?`} />
                </div>
              </td>
              <td>{e.message}</td>
              <td>{localDate(e.createdAt)}</td>
              <td>
                {manage ? (
                  <select value={e.status} aria-label={`Status for enquiry ${e.id}`}
                    onChange={ev => change(e.id, ev.target.value)}>
                    {STATUSES.map(s => <option key={s}>{s}</option>)}
                  </select>
                ) : e.status}
              </td>
            </tr>
          ))}
          {list.length === 0 && <tr><td colSpan="7">No enquiries found.</td></tr>}
        </tbody>
      </table>
    </section>
  );
}
