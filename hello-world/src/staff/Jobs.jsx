import { useCallback, useEffect, useRef, useState } from 'react';
import { api, send } from '../api.js';
import { useFlash } from '../Flash.jsx';
import { can } from '../format.js';
import { scrollToTop } from '../scroll.js';
import Billing from './Billing.jsx';
import CustomerWhatsApp from './CustomerWhatsApp.jsx';
import { useShopInfo } from '../shopInfo.js';

const STATUSES = ['RECEIVED', 'DIAGNOSING', 'IN_REPAIR', 'READY', 'DELIVERED', 'CANCELLED'];

/** The message typed into WhatsApp for a customer, depending on where their repair is. */
function jobMessage(j, shopName) {
  const device = `${j.deviceBrand} ${j.deviceModel}`;
  if (j.status === 'READY') {
    return `Hi ${j.customerName}, your ${device} is repaired and ready for pickup at ${shopName} (repair job #${j.id}).`;
  }
  if (j.status === 'DELIVERED') {
    return `Hi ${j.customerName}, thank you for choosing ${shopName}. We hope your ${device} is working well.`;
  }
  return `Hi ${j.customerName}, this is ${shopName} about your ${device} (repair job #${j.id}).`;
}

const EMPTY = {
  customerName: '', phone: '', deviceBrand: '', deviceModel: '', imei: '', issue: '',
  assignedTo: '', status: 'RECEIVED', estimatedCost: '0', laborCharge: '0',
};

export default function Jobs({ me }) {
  const { say, guard } = useFlash();
  const shop = useShopInfo();
  const [jobs, setJobs] = useState([]);
  const [stats, setStats] = useState({});
  const [staff, setStaff] = useState([]);
  const [q, setQ] = useState('');
  const [filter, setFilter] = useState('');
  const [form, setForm] = useState(EMPTY);
  const [editId, setEditId] = useState(null);
  const [billingId, setBillingId] = useState(null);
  const [billingVersion, setBillingVersion] = useState(0);
  const formRef = useRef(null);

  const load = useCallback(() => guard(async () => {
    const params = new URLSearchParams({ q, status: filter });
    const [list, st, sf] = await Promise.all([
      api(`/api/repairs?${params}`), api('/api/repairs/stats'), api('/api/staff'),
    ]);
    setJobs(list);
    setStats(st);
    setStaff(sf);
  }), [guard, q, filter]);

  // Wait a moment after typing in the search box before asking the server.
  useEffect(() => {
    const t = setTimeout(load, 200);
    return () => clearTimeout(t);
  }, [load]);

  const set = field => ev => setForm(f => ({ ...f, [field]: ev.target.value }));

  function reset() {
    setForm(EMPTY);
    setEditId(null);
  }

  function edit(j) {
    setForm({
      customerName: j.customerName ?? '', phone: j.phone ?? '', deviceBrand: j.deviceBrand ?? '',
      deviceModel: j.deviceModel ?? '', imei: j.imei ?? '', issue: j.issue ?? '',
      assignedTo: j.assignedTo ?? '', status: j.status,
      estimatedCost: String(j.estimatedCost ?? 0), laborCharge: String(j.laborCharge ?? 0),
    });
    setEditId(j.id);
    scrollToTop(formRef.current);
  }

  function submit(ev) {
    ev.preventDefault();
    guard(async () => {
      const body = {
        ...form,
        estimatedCost: Number(form.estimatedCost || 0),
        laborCharge: Number(form.laborCharge || 0),
      };
      await api(editId ? `/api/repairs/${editId}` : '/api/repairs', send(editId ? 'PUT' : 'POST', body));
      say(editId ? 'Repair job updated.' : 'Repair job created.');
      reset();
      setBillingVersion(v => v + 1);
      await load();
    });
  }

  function changeStatus(id, status) {
    guard(async () => {
      await api(`/api/repairs/${id}/status`, send('PATCH', { status }));
      say('Status updated.');
      await load();
    });
  }

  function remove(id) {
    if (!window.confirm(`Delete repair job #${id}? Parts used will be returned to stock.`)) return;
    guard(async () => {
      await api(`/api/repairs/${id}`, { method: 'DELETE' });
      if (billingId === id) setBillingId(null);
      say('Deleted.');
      await load();
    });
  }

  return (
    <>
      <section className="card" aria-label="Repair form" ref={formRef}>
        <h2>{editId ? `Edit repair job #${editId}` : 'New repair job'}</h2>
        <form className="grid" onSubmit={submit}>
          <label>Customer name <input value={form.customerName} onChange={set('customerName')} required maxLength={100} /></label>
          <label>Phone <input value={form.phone} onChange={set('phone')} required maxLength={30} /></label>
          <label>Brand <input value={form.deviceBrand} onChange={set('deviceBrand')} required maxLength={50} /></label>
          <label>Model <input value={form.deviceModel} onChange={set('deviceModel')} required maxLength={80} /></label>
          <label>IMEI / serial <input value={form.imei} onChange={set('imei')} maxLength={40} /></label>
          <label>Assigned technician
            <input value={form.assignedTo} onChange={set('assignedTo')} list="staffList" maxLength={50} />
          </label>
          <datalist id="staffList">{staff.map(s => <option key={s} value={s} />)}</datalist>
          <label>Estimated cost <input type="number" min="0" step="0.01" value={form.estimatedCost} onChange={set('estimatedCost')} /></label>
          <label>Labor charge <input type="number" min="0" step="0.01" value={form.laborCharge} onChange={set('laborCharge')} /></label>
          <label>Status
            <select value={form.status} onChange={set('status')}>
              {STATUSES.map(s => <option key={s}>{s}</option>)}
            </select>
          </label>
          <label className="wide">Issue <input value={form.issue} onChange={set('issue')} required maxLength={500} /></label>
          <div className="actions wide">
            <button type="submit">Save</button>
            {editId && <button type="button" className="secondary" onClick={reset}>Cancel edit</button>}
          </div>
        </form>
      </section>

      {billingId && (
        <Billing jobId={billingId} me={me} version={billingVersion} onClose={() => setBillingId(null)} />
      )}

      <section className="card" aria-label="Repair jobs">
        <h2>Repair jobs</h2>
        <div className="stats">
          {Object.entries(stats).map(([k, v]) => <span className="stat" key={k}>{k}: {v}</span>)}
        </div>
        <div className="filters">
          <input type="search" value={q} onChange={ev => setQ(ev.target.value)}
            placeholder="Search name, phone, model, IMEI" aria-label="Search jobs" />
          <select value={filter} onChange={ev => setFilter(ev.target.value)} aria-label="Filter by status">
            <option value="">All statuses</option>
            {STATUSES.map(s => <option key={s}>{s}</option>)}
          </select>
        </div>
        <table>
          <thead>
            <tr><th>ID</th><th>Customer</th><th>Phone</th><th>Device</th><th>Issue</th><th>Technician</th><th>Status</th><th>Actions</th></tr>
          </thead>
          <tbody>
            {jobs.map(j => (
              <tr key={j.id}>
                <td>{j.id}</td>
                <td>{j.customerName}</td>
                <td>{j.phone}</td>
                <td>{j.deviceBrand} {j.deviceModel}{j.imei && <><br /><small>{j.imei}</small></>}</td>
                <td>{j.issue}</td>
                <td>{j.assignedTo}</td>
                <td>
                  <select value={j.status} aria-label={`Status for job ${j.id}`}
                    onChange={ev => changeStatus(j.id, ev.target.value)}>
                    {STATUSES.map(s => <option key={s}>{s}</option>)}
                  </select>
                </td>
                <td>
                  <div className="row-actions">
                    <button className="small" onClick={() => edit(j)}>Edit</button>
                    <button className="small" onClick={() => setBillingId(j.id)}>Billing</button>
                    <CustomerWhatsApp phone={j.phone} label={j.status === 'READY' ? 'WhatsApp: ready' : 'WhatsApp'}
                      text={jobMessage(j, shop.name)} />
                    {can(me, 'ADMIN') && <button className="small danger" onClick={() => remove(j.id)}>Delete</button>}
                  </div>
                </td>
              </tr>
            ))}
            {jobs.length === 0 && <tr><td colSpan="8">No repair jobs found.</td></tr>}
          </tbody>
        </table>
      </section>
    </>
  );
}
