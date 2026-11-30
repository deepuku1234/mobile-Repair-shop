import { useCallback, useEffect, useState } from 'react';
import { api, send } from '../api.js';
import { useFlash } from '../Flash.jsx';
import { GRADE_LABELS, can, money, price } from '../format.js';
import { useShopInfo } from '../shopInfo.js';
import FormDialog from '../components/FormDialog.jsx';
import CustomerWhatsApp from './CustomerWhatsApp.jsx';

/** Customers who want to sell their phone to the shop. */
export default function SellRequests({ me, onListingCreated }) {
  const { say, guard } = useFlash();
  const [status, setStatus] = useState('PENDING');
  const [list, setList] = useState([]);

  const load = useCallback(() => guard(async () => {
    setList(await api(`/api/sell-requests?status=${encodeURIComponent(status)}`));
  }), [guard, status]);

  useEffect(() => { load(); }, [load]);

  const manage = can(me, 'ADMIN', 'FRONTDESK');
  const shop = useShopInfo();

  // The request a pop-up form is open for: { kind: 'offer' | 'buy', r }.
  const [dialog, setDialog] = useState(null);

  async function saveOffer(r, v) {
    await api(`/api/sell-requests/${r.id}/offer`, send('POST', { offerPrice: Number(v.offerPrice), note: v.note }));
    say('Offer saved. Tell the customer to bring the phone in.');
    // The request is no longer PENDING, so follow it to the OFFERED list where "Bought" lives.
    if (status === 'OFFERED') await guard(load);
    else setStatus('OFFERED');
  }

  async function savePurchase(r, v) {
    const phone = await api(`/api/sell-requests/${r.id}/purchase`, send('POST', {
      listingPrice: Number(v.listingPrice),
      color: v.color || null,
      batteryHealth: v.batteryHealth === '' ? null : Number(v.batteryHealth),
    }));
    say(`Phone #${phone.id} is now listed for sale.`);
    await guard(load);
    onListingCreated();
  }

  function reject(r) {
    if (!window.confirm(`Reject request #${r.id}?`)) return;
    guard(async () => {
      await api(`/api/sell-requests/${r.id}/reject`, send('POST', { note: '' }));
      say('Request rejected.');
      await load();
    });
  }

  return (
    <section className="card" aria-label="Sell requests">
      <h2>Customers selling to us</h2>
      <div className="filters">
        <select value={status} onChange={ev => setStatus(ev.target.value)} aria-label="Filter sell requests">
          <option value="">All</option>
          <option>PENDING</option><option>OFFERED</option><option>PURCHASED</option>
          <option>REJECTED</option><option>CANCELLED</option>
        </select>
      </div>
      <table>
        <thead>
          <tr><th>#</th><th>Customer</th><th>Phone</th><th>Condition</th><th className="num">Asking</th><th className="num">Offer</th><th>Status</th><th>Actions</th></tr>
        </thead>
        <tbody>
          {list.map(r => {
            const open = r.status === 'PENDING' || r.status === 'OFFERED';
            return (
              <tr key={r.id}>
                <td>{r.id}</td>
                <td>{r.name}<br /><small>{r.phone}</small></td>
                <td>
                  {r.brand} {r.model}<br />
                  <small>
                    {r.storage}{r.imei && ` | ${r.imei}`}
                    {r.description && <><br />{r.description}</>}
                  </small>
                </td>
                <td>{GRADE_LABELS[r.conditionGrade] || r.conditionGrade}</td>
                <td className="num">{money(r.askingPrice)}</td>
                <td className="num">{r.offerPrice != null ? money(r.offerPrice) : ''}</td>
                <td>{r.status}{r.usedPhoneId && <><br /><small>Phone #{r.usedPhoneId}</small></>}</td>
                <td>
                  <div className="row-actions">
                    {manage && open && (
                      <>
                        <button className="small" onClick={() => setDialog({ kind: 'offer', r })}>{r.status === 'OFFERED' ? 'Change offer' : 'Make offer'}</button>
                        {r.status === 'OFFERED' && <button className="small" onClick={() => setDialog({ kind: 'buy', r })}>Bought - list it</button>}
                        <button className="small danger" onClick={() => reject(r)}>Reject</button>
                      </>
                    )}
                    <CustomerWhatsApp phone={r.phone} text={r.offerPrice != null && r.status === 'OFFERED'
                      ? `Hi ${r.name}, ${shop.name} can offer Rs ${price(r.offerPrice)} for your ${r.brand} ${r.model} (request #${r.id}). Bring it in whenever suits you.`
                      : `Hi ${r.name}, this is ${shop.name} about your ${r.brand} ${r.model} (request #${r.id}).`} />
                  </div>
                </td>
              </tr>
            );
          })}
          {list.length === 0 && <tr><td colSpan="8">No requests found.</td></tr>}
        </tbody>
      </table>

      {dialog?.kind === 'offer' && (
        <FormDialog title={`Offer for ${dialog.r.brand} ${dialog.r.model}`} submitLabel="Save offer"
          intro={`${dialog.r.name} is asking Rs ${money(dialog.r.askingPrice)} (${GRADE_LABELS[dialog.r.conditionGrade] || dialog.r.conditionGrade}).`}
          onSubmit={v => saveOffer(dialog.r, v)} onClose={() => setDialog(null)}>
          <label>Your offer (Rs)
            <input name="offerPrice" type="number" min="1" step="0.01" required autoFocus
              defaultValue={dialog.r.offerPrice ?? ''} />
          </label>
          <label>Note for the shop (optional)
            <input name="note" maxLength={500} defaultValue={dialog.r.staffNote ?? ''} placeholder="e.g. Screen has a small scratch" />
          </label>
        </FormDialog>
      )}

      {dialog?.kind === 'buy' && (
        <FormDialog title={`List ${dialog.r.brand} ${dialog.r.model} for sale`} submitLabel="List for sale"
          intro={`You are paying Rs ${money(dialog.r.offerPrice)}. That is saved as the cost price.`}
          onSubmit={v => savePurchase(dialog.r, v)} onClose={() => setDialog(null)}>
          <label>Selling price (Rs)
            <input name="listingPrice" type="number" min="1" step="0.01" required autoFocus />
          </label>
          <div className="auto-grid">
            <label>Colour (optional) <input name="color" maxLength={30} /></label>
            <label>Battery health % (optional) <input name="batteryHealth" type="number" min="0" max="100" step="1" /></label>
          </div>
        </FormDialog>
      )}
    </section>
  );
}
