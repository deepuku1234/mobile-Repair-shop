import { useCallback, useEffect, useRef, useState } from 'react';
import { api, send } from '../api.js';
import { useFlash } from '../Flash.jsx';
import { GRADE_LABELS, can, money } from '../format.js';
import { scrollToTop } from '../scroll.js';
import PhotoPanel from './PhotoPanel.jsx';
import SellRequests from './SellRequests.jsx';
import Enquiries from './Enquiries.jsx';
import FormDialog from '../components/FormDialog.jsx';

const EMPTY = {
  brand: '', model: '', storage: '', color: '', conditionGrade: 'GOOD', batteryHealth: '',
  imei: '', costPrice: '0', price: '', description: '',
};

export default function UsedPhones({ me }) {
  const { say, guard } = useFlash();
  const [phones, setPhones] = useState([]);
  const [q, setQ] = useState('');
  const [filter, setFilter] = useState('');
  const [form, setForm] = useState(EMPTY);
  const [editId, setEditId] = useState(null);
  const [photoPhone, setPhotoPhone] = useState(null);
  const [selling, setSelling] = useState(null); // phone the "Mark as sold" form is open for
  // Bumped when another section changes the phone list (e.g. a purchase creates a listing).
  const [version, setVersion] = useState(0);
  const formRef = useRef(null);

  const load = useCallback(() => guard(async () => {
    const params = new URLSearchParams({ q, status: filter });
    setPhones(await api(`/api/used-phones?${params}`));
  }), [guard, q, filter]);

  useEffect(() => {
    const t = setTimeout(load, 200);
    return () => clearTimeout(t);
  }, [load, version]);

  const manage = can(me, 'ADMIN', 'FRONTDESK');
  const set = field => ev => setForm(f => ({ ...f, [field]: ev.target.value }));
  const reset = () => { setForm(EMPTY); setEditId(null); };

  function edit(p) {
    setForm({
      brand: p.brand, model: p.model, storage: p.storage ?? '', color: p.color ?? '',
      conditionGrade: p.conditionGrade, batteryHealth: p.batteryHealth ?? '', imei: p.imei ?? '',
      costPrice: String(p.costPrice), price: String(p.price), description: p.description ?? '',
    });
    setEditId(p.id);
    scrollToTop(formRef.current);
  }

  function submit(ev) {
    ev.preventDefault();
    guard(async () => {
      const body = {
        ...form,
        batteryHealth: form.batteryHealth === '' ? null : Number(form.batteryHealth),
        price: Number(form.price),
        costPrice: Number(form.costPrice || 0),
      };
      await api(editId ? `/api/used-phones/${editId}` : '/api/used-phones', send(editId ? 'PUT' : 'POST', body));
      say('Phone saved.');
      reset();
      await load();
    });
  }

  function setStatus(id, status) {
    guard(async () => {
      await api(`/api/used-phones/${id}/status`, send('PATCH', { status }));
      say('Phone updated.');
      await load();
    });
  }

  async function sell(p, v) {
    await api(`/api/used-phones/${p.id}/sell`, send('POST', {
      soldPrice: Number(v.soldPrice), buyerName: v.buyerName, buyerPhone: v.buyerPhone,
    }));
    say('Marked as sold.');
    await guard(load);
  }

  function remove(id) {
    if (!window.confirm('Delete this phone and its enquiries?')) return;
    guard(async () => {
      await api(`/api/used-phones/${id}`, { method: 'DELETE' });
      if (photoPhone?.id === id) setPhotoPhone(null);
      say('Phone deleted.');
      await load();
    });
  }

  return (
    <>
      {manage && (
        <section className="card" aria-label="Phone form" ref={formRef}>
          <h2>{editId ? `Edit phone #${editId}` : 'Add a phone for sale'}</h2>
          <p>
            Customers browse these at <a href="/shop" target="_blank" rel="noopener">/shop</a>. Only phones set to
            AVAILABLE are shown, and IMEI and cost are never shown.
          </p>
          <form className="grid" onSubmit={submit}>
            <label>Brand <input value={form.brand} onChange={set('brand')} required maxLength={50} /></label>
            <label>Model <input value={form.model} onChange={set('model')} required maxLength={80} /></label>
            <label>Storage <input value={form.storage} onChange={set('storage')} maxLength={20} placeholder="128GB" /></label>
            <label>Colour <input value={form.color} onChange={set('color')} maxLength={30} /></label>
            <label>Condition
              <select value={form.conditionGrade} onChange={set('conditionGrade')}>
                {Object.entries(GRADE_LABELS).map(([k, v]) => <option key={k} value={k}>{v}</option>)}
              </select>
            </label>
            <label>Battery health % <input type="number" min="0" max="100" step="1" value={form.batteryHealth} onChange={set('batteryHealth')} /></label>
            <label>IMEI <input value={form.imei} onChange={set('imei')} maxLength={40} /></label>
            <label>Cost price <input type="number" min="0" step="0.01" value={form.costPrice} onChange={set('costPrice')} /></label>
            <label>Selling price <input type="number" min="0.01" step="0.01" value={form.price} onChange={set('price')} required /></label>
            <label className="wide">Description <input value={form.description} onChange={set('description')} maxLength={1000} /></label>
            <div className="actions wide">
              <button type="submit">Save phone</button>
              {editId && <button type="button" className="secondary" onClick={reset}>Cancel edit</button>}
            </div>
          </form>
        </section>
      )}

      <section className="card" aria-label="Phones in stock">
        <h2>Phones</h2>
        <div className="filters">
          <input type="search" value={q} onChange={ev => setQ(ev.target.value)}
            placeholder="Search brand, model, IMEI" aria-label="Search phones" />
          <select value={filter} onChange={ev => setFilter(ev.target.value)} aria-label="Filter by status">
            <option value="">All statuses</option>
            <option>AVAILABLE</option><option>RESERVED</option><option>HIDDEN</option><option>SOLD</option>
          </select>
        </div>
        <table>
          <thead>
            <tr><th>ID</th><th>Phone</th><th>Condition</th><th>IMEI</th><th className="num">Cost</th><th className="num">Price</th><th>Status</th><th>Actions</th></tr>
          </thead>
          <tbody>
            {phones.map(p => (
              <tr key={p.id}>
                <td>{p.id}</td>
                <td>
                  {p.brand} {p.model}<br />
                  <small>
                    {[p.storage, p.color].filter(Boolean).join(', ')}
                    {p.batteryHealth != null && ` | battery ${p.batteryHealth}%`}
                  </small>
                </td>
                <td>{GRADE_LABELS[p.conditionGrade] || p.conditionGrade}</td>
                <td>{p.imei}</td>
                <td className="num">{money(p.costPrice)}</td>
                <td className="num">{money(p.status === 'SOLD' ? p.soldPrice : p.price)}</td>
                <td>
                  {p.status}
                  {p.status === 'SOLD' && <><br /><small>{p.buyerName} {p.buyerPhone}</small></>}
                </td>
                <td>
                  <div className="row-actions">
                    <button className="small secondary" onClick={() => setPhotoPhone(p)}>Photos</button>
                    {manage && p.status !== 'SOLD' && (
                      <>
                        <button className="small" onClick={() => edit(p)}>Edit</button>
                        <button className="small" onClick={() => setSelling(p)}>Mark sold</button>
                        {p.status !== 'AVAILABLE' && <button className="small secondary" onClick={() => setStatus(p.id, 'AVAILABLE')}>Show</button>}
                        {p.status !== 'RESERVED' && <button className="small secondary" onClick={() => setStatus(p.id, 'RESERVED')}>Reserve</button>}
                        {p.status !== 'HIDDEN' && <button className="small secondary" onClick={() => setStatus(p.id, 'HIDDEN')}>Hide</button>}
                      </>
                    )}
                    {can(me, 'ADMIN') && <button className="small danger" onClick={() => remove(p.id)}>Delete</button>}
                  </div>
                </td>
              </tr>
            ))}
            {phones.length === 0 && <tr><td colSpan="8">No phones found.</td></tr>}
          </tbody>
        </table>
      </section>

      {photoPhone && (
        <PhotoPanel key={photoPhone.id} phone={photoPhone} me={me}
          onChanged={() => setVersion(v => v + 1)} onClose={() => setPhotoPhone(null)} />
      )}

      {selling && (
        <FormDialog title={`Mark ${selling.brand} ${selling.model} as sold`} submitLabel="Mark sold"
          intro={`Listed at Rs ${money(selling.price)}.`}
          onSubmit={v => sell(selling, v)} onClose={() => setSelling(null)}>
          <label>Sale price (Rs)
            <input name="soldPrice" type="number" min="0.01" step="0.01" required defaultValue={selling.price} />
          </label>
          <label>Buyer name
            <input name="buyerName" required maxLength={100} autoFocus autoComplete="off" />
          </label>
          <label>Buyer phone (optional)
            <input name="buyerPhone" type="tel" maxLength={30} autoComplete="off" />
          </label>
        </FormDialog>
      )}

      <SellRequests me={me} onListingCreated={() => setVersion(v => v + 1)} />
      <Enquiries me={me} />
    </>
  );
}
