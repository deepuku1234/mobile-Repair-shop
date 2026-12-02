import { useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import { api, send } from '../api.js';
import { FlashProvider, useFlash } from '../Flash.jsx';
import { hhmm, longDate } from '../format.js';
import { PublicPage } from '../components/Public.jsx';
import { forgetLastBooking, loadLastBooking } from '../booking/remember.js';
import { useOtp } from '../useOtp.jsx';

/**
 * Cancel a booking with its number and phone. Kept on its own page (linked from the booking
 * confirmation and the footer) so people who are booking are not shown a cancel form.
 */
export default function Cancel() {
  return (
    <PublicPage width={560} fabText="Hi, I need help with my booking.">
      <FlashProvider>
        <CancelForm />
      </FlashProvider>
    </PublicPage>
  );
}

function CancelForm() {
  const { say } = useFlash();
  const otp = useOtp();
  const [otpRequired, setOtpRequired] = useState(false);
  // Filled in automatically on the phone that made the booking.
  const [form, setForm] = useState(() => {
    const last = loadLastBooking();
    return { id: last.id ? String(last.id) : '', phone: last.phone ?? '' };
  });
  const [busy, setBusy] = useState(false);
  const [done, setDone] = useState(null);

  useEffect(() => {
    api('/api/public/booking-info').then(i => setOtpRequired(Boolean(i.otpRequired))).catch(() => {});
  }, []);

  async function cancelBooking(ev) {
    ev.preventDefault();
    if (!window.confirm(`Cancel booking ${form.id}?`)) return;
    setBusy(true);
    try {
      // Booking numbers are easy to guess, so cancelling needs a WhatsApp code too when verification is on.
      let otpToken = null;
      if (otpRequired) {
        otpToken = await otp.ask(form.phone, 'CANCEL', '');
        if (!otpToken) return;
      }
      const a = await api('/api/public/appointments/cancel',
        send('POST', { id: Number(form.id), phone: form.phone, otpToken }));
      forgetLastBooking();
      setForm({ id: '', phone: '' });
      setDone(a);
      say('', true);
    } catch (e) {
      say(e.message, false);
      if (/verif/i.test(e.message)) otp.forget();
    } finally {
      setBusy(false);
    }
  }

  if (done) {
    return (
      <section className="card" aria-label="Booking cancelled">
        <h2>Booking cancelled</h2>
        <p>Booking {done.id} for {longDate(done.appointmentDate)} at {hhmm(done.slotTime)} has been cancelled.</p>
        <Link to="/book" className="btn btn-primary">Book a new time</Link>
      </section>
    );
  }

  return (
    <section className="card" aria-label="Cancel a booking">
      <h2>Cancel a booking</h2>
      <p className="muted">Enter your booking number and the phone number you booked with.</p>
      <form className="stack" onSubmit={cancelBooking}>
        <label>Booking number
          <input type="number" inputMode="numeric" min="1" value={form.id} required
            onChange={ev => setForm(f => ({ ...f, id: ev.target.value }))} />
        </label>
        <label>Phone number used to book
          <input type="tel" inputMode="tel" value={form.phone} required
            onChange={ev => setForm(f => ({ ...f, phone: ev.target.value }))} />
        </label>
        <div>
          <button type="submit" className="danger" disabled={busy}>Cancel booking</button>
        </div>
      </form>
      <p className="muted small-print">Want a different time instead? <Link to="/book">Book a new one</Link> first, then cancel this one.</p>
      {otp.dialog}
    </section>
  );
}
