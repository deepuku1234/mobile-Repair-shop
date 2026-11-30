import { useEffect, useState } from 'react';
import { Link, useNavigate, useParams } from 'react-router-dom';
import { api } from '../api.js';
import { localDateTime, money } from '../format.js';

/** Printable invoice for one repair job. Needs a signed-in staff member. */
export default function Invoice() {
  const { id } = useParams();
  const navigate = useNavigate();
  const [inv, setInv] = useState(null);
  const [error, setError] = useState('');

  useEffect(() => {
    api(`/api/repairs/${encodeURIComponent(id)}/invoice`)
      .then(setInv)
      .catch(e => (e.status === 401 ? navigate('/login') : setError(e.message)));
  }, [id, navigate]);

  return (
    <main>
      <section className="card" aria-live="polite">
        {error && <p className="err">{error}</p>}
        {!inv && !error && 'Loading...'}
        {inv && (
          <>
            <h2>Invoice for repair job #{inv.jobId}</h2>
            <p>
              <strong>{inv.customerName}</strong> ({inv.phone})<br />
              {inv.device} - {inv.issue}<br />
              Status: {inv.status}
            </p>
            <table>
              <thead>
                <tr><th>Item</th><th className="num">Qty</th><th className="num">Unit price</th><th className="num">Total</th></tr>
              </thead>
              <tbody>
                <tr><td>Labor</td><td className="num">1</td><td className="num">{money(inv.laborCharge)}</td><td className="num">{money(inv.laborCharge)}</td></tr>
                {inv.parts.map(p => (
                  <tr key={p.id}>
                    <td>{p.partName}</td><td className="num">{p.quantity}</td>
                    <td className="num">{money(p.unitPrice)}</td><td className="num">{money(p.lineTotal)}</td>
                  </tr>
                ))}
              </tbody>
              <tfoot>
                <tr><th colSpan="3" className="num">Total</th><th className="num">{money(inv.total)}</th></tr>
                <tr><th colSpan="3" className="num">Paid</th><th className="num">{money(inv.paid)}</th></tr>
                <tr><th colSpan="3" className="num">Balance due</th><th className="num">{money(inv.balance)}</th></tr>
              </tfoot>
            </table>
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
          </>
        )}
      </section>
      <p className="no-print">
        <button type="button" onClick={() => window.print()}>Print</button>{' '}
        <Link to="/staff/jobs">Back to jobs</Link>
      </p>
    </main>
  );
}
