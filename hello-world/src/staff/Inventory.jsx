import { useCallback, useEffect, useRef, useState } from 'react';
import { api, send } from '../api.js';
import { useFlash } from '../Flash.jsx';
import { can, money } from '../format.js';
import { scrollToTop } from '../scroll.js';

const EMPTY = { name: '', sku: '', quantity: '0', minQuantity: '0', unitPrice: '0' };

export default function Inventory({ me }) {
  const { say, guard } = useFlash();
  const [parts, setParts] = useState([]);
  const [form, setForm] = useState(EMPTY);
  const [editId, setEditId] = useState(null);
  const formRef = useRef(null);

  const load = useCallback(() => guard(async () => setParts(await api('/api/parts'))), [guard]);
  useEffect(() => { load(); }, [load]);

  const set = field => ev => setForm(f => ({ ...f, [field]: ev.target.value }));
  const reset = () => { setForm(EMPTY); setEditId(null); };

  function edit(p) {
    setForm({
      name: p.name, sku: p.sku, quantity: String(p.quantity),
      minQuantity: String(p.minQuantity), unitPrice: String(p.unitPrice),
    });
    setEditId(p.id);
    scrollToTop(formRef.current);
  }

  function submit(ev) {
    ev.preventDefault();
    guard(async () => {
      const body = {
        name: form.name, sku: form.sku, quantity: Number(form.quantity),
        minQuantity: Number(form.minQuantity), unitPrice: Number(form.unitPrice),
      };
      await api(editId ? `/api/parts/${editId}` : '/api/parts', send(editId ? 'PUT' : 'POST', body));
      say('Part saved.');
      reset();
      await load();
    });
  }

  function remove(id) {
    if (!window.confirm('Delete this part?')) return;
    guard(async () => {
      await api(`/api/parts/${id}`, { method: 'DELETE' });
      say('Part deleted.');
      await load();
    });
  }

  const canEdit = can(me, 'ADMIN', 'TECHNICIAN');

  return (
    <>
      {canEdit && (
        <section className="card" aria-label="Part form" ref={formRef}>
          <h2>{editId ? `Edit part #${editId}` : 'Add part'}</h2>
          <form className="grid" onSubmit={submit}>
            <label>Name <input value={form.name} onChange={set('name')} required maxLength={100} /></label>
            <label>SKU <input value={form.sku} onChange={set('sku')} required maxLength={50} /></label>
            <label>Quantity <input type="number" min="0" step="1" value={form.quantity} onChange={set('quantity')} required /></label>
            <label>Low-stock level <input type="number" min="0" step="1" value={form.minQuantity} onChange={set('minQuantity')} required /></label>
            <label>Unit price <input type="number" min="0" step="0.01" value={form.unitPrice} onChange={set('unitPrice')} required /></label>
            <div className="actions">
              <button type="submit">Save part</button>
              {editId && <button type="button" className="secondary" onClick={reset}>Cancel</button>}
            </div>
          </form>
        </section>
      )}

      <section className="card" aria-label="Inventory">
        <h2>Parts inventory</h2>
        <table>
          <thead>
            <tr><th>Name</th><th>SKU</th><th className="num">In stock</th><th className="num">Low at</th><th className="num">Price</th><th>Actions</th></tr>
          </thead>
          <tbody>
            {parts.map(p => (
              <tr key={p.id} className={p.quantity <= p.minQuantity ? 'low' : ''}>
                <td>{p.name}</td><td>{p.sku}</td>
                <td className="num">{p.quantity}{p.quantity <= p.minQuantity ? ' (low)' : ''}</td>
                <td className="num">{p.minQuantity}</td>
                <td className="num">{money(p.unitPrice)}</td>
                <td>
                  <div className="row-actions">
                    {canEdit && <button className="small" onClick={() => edit(p)}>Edit</button>}
                    {can(me, 'ADMIN') && <button className="small danger" onClick={() => remove(p.id)}>Delete</button>}
                  </div>
                </td>
              </tr>
            ))}
            {parts.length === 0 && <tr><td colSpan="6">No parts yet.</td></tr>}
          </tbody>
        </table>
      </section>
    </>
  );
}
