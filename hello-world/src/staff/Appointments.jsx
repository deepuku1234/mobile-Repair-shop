import { useCallback, useEffect, useState } from 'react';
import { api, send } from '../api.js';
import { useFlash } from '../Flash.jsx';
import { can, hhmm, money } from '../format.js';

/** The typed pickup address as one line. A customer who shared their location may have typed none. */
function pickupText(a) {
  const text = [a.pickupAddress, a.pickupLandmark && `near ${a.pickupLandmark}`].filter(Boolean).join(', ');
  const withPincode = a.pickupPincode ? `${text}${text ? ' - ' : ''}${a.pickupPincode}` : text;
  return withPincode || 'Location pin only (no typed address)';
}

export default function Appointments({ me }) {
  const { say, guard } = useFlash();
  const [date, setDate] = useState('');
  const [list, setList] = useState([]);

  const load = useCallback(() => guard(async () => {
    setList(await api('/api/appointments' + (date ? `?date=${encodeURIComponent(date)}` : '')));
  }), [guard, date]);

  useEffect(() => { load(); }, [load]);

  const manage = can(me, 'ADMIN', 'FRONTDESK');

  function convert(id) {
    guard(async () => {
      const job = await api(`/api/appointments/${id}/convert`, { method: 'POST' });
      say(`Repair job #${job.id} created from the appointment.`);
      await load();
    });
  }

  function setStatus(id, status) {
    if (!window.confirm(`Mark appointment #${id} as ${status}?`)) return;
    guard(async () => {
      await api(`/api/appointments/${id}/status`, send('PATCH', { status }));
      say('Appointment updated.');
      await load();
    });
  }

  return (
    <section className="card" aria-label="Appointments">
      <h2>Appointments</h2>
      <p>Customers book at <a href="/book" target="_blank" rel="noopener">/book</a>, either a pickup from their address or a shop visit.</p>
      <div className="filters">
        <label>Date <input type="date" value={date} onChange={ev => setDate(ev.target.value)} /></label>
        <button type="button" className="secondary small" onClick={() => setDate('')}>Show all upcoming</button>
      </div>
      <table>
        <thead>
          <tr><th>#</th><th>Date</th><th>Time</th><th>Type</th><th>Customer</th><th>Phone</th><th>Device</th><th>Issue</th><th className="num">Estimate</th><th>Status</th><th>Actions</th></tr>
        </thead>
        <tbody>
          {list.map(a => (
            <tr key={a.id}>
              <td>{a.id}</td>
              <td>{a.appointmentDate}</td>
              <td>{hhmm(a.slotTime)}</td>
              <td>
                {a.serviceType === 'PICKUP' ? (
                  <>
                    <span className="badge badge-pickup">Pickup</span>
                    <span className="pickup-address">{pickupText(a)}</span>
                    {a.pickupLat != null ? (
                      <>
                        {/* The exact spot the customer shared: more reliable than searching the typed address. */}
                        <a className="small-link" target="_blank" rel="noopener noreferrer"
                          href={`https://www.google.com/maps/search/?api=1&query=${a.pickupLat},${a.pickupLng}`}>
                          Open pin in Maps
                        </a>
                        {a.pickupAccuracyM != null && (
                          <span className="pin-note">
                            {a.pickupAccuracyM > 100 ? `rough pin, ±${a.pickupAccuracyM} m` : `±${a.pickupAccuracyM} m`}
                          </span>
                        )}
                      </>
                    ) : (
                      <a className="small-link" target="_blank" rel="noopener noreferrer"
                        href={`https://www.google.com/maps/search/?api=1&query=${encodeURIComponent(
                          `${a.pickupAddress} ${a.pickupPincode}`)}`}>Open in Maps</a>
                    )}
                  </>
                ) : <span className="badge">Shop visit</span>}
              </td>
              <td>{a.customerName}</td>
              <td>{a.phone}</td>
              <td>{a.deviceBrand} {a.deviceModel}</td>
              <td>{a.issue}</td>
              <td className="num">{a.estimatedPrice == null ? '-' : money(a.estimatedPrice)}</td>
              <td>{a.status}{a.repairJobId && <><br /><small>Job #{a.repairJobId}</small></>}</td>
              <td>
                <div className="row-actions">
                  {manage && a.status === 'BOOKED' && (
                    <>
                      <button className="small" onClick={() => convert(a.id)}>
                        {a.serviceType === 'PICKUP' ? 'Picked up - create job' : 'Arrived - create job'}
                      </button>
                      <button className="small secondary" onClick={() => setStatus(a.id, 'NO_SHOW')}>No-show</button>
                      <button className="small danger" onClick={() => setStatus(a.id, 'CANCELLED')}>Cancel</button>
                    </>
                  )}
                </div>
              </td>
            </tr>
          ))}
          {list.length === 0 && <tr><td colSpan="11">No appointments found.</td></tr>}
        </tbody>
      </table>
    </section>
  );
}
