import { useCallback, useEffect, useState } from 'react';
import { api, send } from '../api.js';
import { useFlash } from '../Flash.jsx';
import { can, localDateTime, money } from '../format.js';
import { useScrollIntoView } from '../scroll.js';

/** Invoice, parts and payments for one repair job. */
export default function Billing({ jobId, me, version, onClose }) {
  const { say, guard } = useFlash();
  const [inv, setInv] = useState(null);
  const [parts, setParts] = useState([]);
  const [partId, setPartId] = useState('');
  const [qty, setQty] = useState('1');
  const [payAmount, setPayAmount] = useState('');
  const [method, setMethod] = useState('CASH');
  const panelRef = useScrollIntoView(jobId);

  const refresh = useCallback(() => guard(async () => {
    const [i, p] = await Promise.all([api(`/api/repairs/${jobId}/invoice`), api('/api/parts')]);
    setInv(i);
    setParts(p);
    setPayAmount(i.balance > 0 ? String(i.balance) : '');
  }), [guard, jobId]);

  // `version` changes when the job itself was edited, so totals stay current.
  useEffect(() => { refresh(); }, [refresh, version]);

  if (!inv) return <section className="card" aria-label="Billing" ref={panelRef}><p>Loading billing...</p></section>;

  const selectedPart = partId || String(parts.find(p => p.quantity > 0)?.id ?? '');

  function addPart(ev) {
    ev.preventDefault();
    guard(async () => {
      await api(`/api/repairs/${jobId}/parts`, send('POST', { partId: Number(selectedPart), quantity: Number(qty) }));
      say('Part added.');
      await refresh();
    });
  }

  function removePart(lineId) {
    guard(async () => {
      await api(`/api/repairs/${jobId}/parts/${lineId}`, { method: 'DELETE' });
      say('Part removed and returned to stock.');
      await refresh();
    });
  }

  function pay(ev) {
    ev.preventDefault();
    guard(async () => {
      await api(`/api/repairs/${jobId}/payments`, send('POST', { amount: payAmount, method }));
      say('Payment recorded.');
      await refresh();
    });
  }

  const canParts = can(me, 'ADMIN', 'TECHNICIAN');
  const canPay = can(me, 'ADMIN', 'FRONTDESK');

  return (
    <section className="card" aria-label="Billing" ref={panelRef}>
      <h2>Billing for job #{inv.jobId} - {inv.customerName} ({inv.device})</h2>
      <table>
        <thead>
          <tr><th>Item</th><th className="num">Qty</th><th className="num">Unit price</th><th className="num">Total</th><th></th></tr>
        </thead>
        <tbody>
          <tr><td>Labor</td><td className="num">1</td><td className="num">{money(inv.laborCharge)}</td><td className="num">{money(inv.laborCharge)}</td><td></td></tr>
          {inv.parts.map(p => (
            <tr key={p.id}>
              <td>{p.partName}</td>
              <td className="num">{p.quantity}</td>
              <td className="num">{money(p.unitPrice)}</td>
              <td className="num">{money(p.lineTotal)}</td>
              <td>{canParts && <button className="small danger" onClick={() => removePart(p.id)}>Remove</button>}</td>
            </tr>
          ))}
        </tbody>
        <tfoot>
          <tr><th colSpan="3" className="num">Total</th><th className="num">{money(inv.total)}</th><td></td></tr>
          <tr><th colSpan="3" className="num">Paid</th><th className="num">{money(inv.paid)}</th><td></td></tr>
          <tr><th colSpan="3" className="num">Balance due</th><th className="num">{money(inv.balance)}</th><td></td></tr>
        </tfoot>
      </table>

      {canParts && (
        <form className="inline" onSubmit={addPart}>
          <label>Add part
            <select value={selectedPart} onChange={ev => setPartId(ev.target.value)} required>
              {parts.map(p => (
                <option key={p.id} value={p.id} disabled={p.quantity <= 0}>
                  {p.name} ({p.quantity} in stock, {money(p.unitPrice)})
                </option>
              ))}
            </select>
          </label>
          <label>Qty <input type="number" min="1" step="1" value={qty} onChange={ev => setQty(ev.target.value)} required /></label>
          <button type="submit" className="small">Add</button>
        </form>
      )}

      {canPay && (
        <form className="inline" onSubmit={pay}>
          <label>Payment amount
            <input type="number" min="0.01" step="0.01" max={inv.balance} value={payAmount}
              onChange={ev => setPayAmount(ev.target.value)} required />
          </label>
          <label>Method
            <select value={method} onChange={ev => setMethod(ev.target.value)}>
              <option>CASH</option><option>CARD</option><option>UPI</option><option>OTHER</option>
            </select>
          </label>
          <button type="submit" className="small">Record payment</button>
        </form>
      )}

      {inv.payments.length > 0 && (
        <>
          <h3>Payments</h3>
          <ul>
            {inv.payments.map((p, i) => (
              <li key={i}>{localDateTime(p.paidAt)} - {p.method} - {money(p.amount)}</li>
            ))}
          </ul>
        </>
      )}

      <p><a href={`/invoice/${inv.jobId}`} target="_blank" rel="noopener">Open printable invoice</a></p>
      <button type="button" className="secondary small" onClick={onClose}>Close</button>
    </section>
  );
}
