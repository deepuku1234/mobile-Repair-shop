import { useCallback, useEffect, useState } from 'react';
import { api, send } from '../api.js';
import { FlashProvider, useFlash } from '../Flash.jsx';
import { hhmm, longDate, price } from '../format.js';
import { PublicPage, WhatsAppButton } from '../components/Public.jsx';
import { CheckIcon } from '../components/Icons.jsx';

const OTHER = '__other__';

const EMPTY = { customerName: '', phone: '', deviceBrand: '', deviceModel: '', issue: '' };

export default function Book() {
  return (
    <PublicPage width={760} fabText="Hi, I have a question about a repair.">
      <FlashProvider>
        <BookForm />
      </FlashProvider>
    </PublicPage>
  );
}

function BookForm() {
  const { say } = useFlash();
  const [info, setInfo] = useState(null);
  const [form, setForm] = useState(EMPTY);
  const [date, setDate] = useState('');
  const [slots, setSlots] = useState(null);
  const [slot, setSlot] = useState('');
  const [booked, setBooked] = useState(null);
  const [busy, setBusy] = useState(false);
  const [cancel, setCancel] = useState({ id: '', phone: '' });
  const [models, setModels] = useState([]);
  const [brandChoice, setBrandChoice] = useState('');
  const [modelId, setModelId] = useState('');
  const [issues, setIssues] = useState([]);

  useEffect(() => {
    api('/api/public/booking-info').then(setInfo).catch(e => say(e.message, false));
  }, [say]);

  // clearMessage: true when the person picked a new date (old messages are no longer relevant).
  // Refreshing after a booking or cancellation keeps the confirmation message visible.
  const loadSlots = useCallback(async (d, clearMessage = false) => {
    if (!d) { setSlots(null); return; }
    try {
      setSlots(await api(`/api/public/slots?date=${encodeURIComponent(d)}`));
      if (clearMessage) say('', true);
    } catch (e) {
      setSlots(null);
      say(e.message, false);
    }
  }, [say]);

  useEffect(() => {
    setSlot('');
    loadSlots(date, true);
  }, [date, loadSlots]);

  const set = field => ev => setForm(f => ({ ...f, [field]: ev.target.value }));

  // Repair price list: brand -> model -> issue (with price) dropdowns.
  useEffect(() => {
    api('/api/public/repair-prices/models').then(setModels).catch(() => setModels([]));
  }, []);

  const brands = [...new Set(models.map(m => m.brand))];
  const modelsOfBrand = models.filter(m => m.brand === brandChoice);
  const selectedIssue = issues.find(i => i.issue === form.issue);

  function pickBrand(value) {
    setBrandChoice(value);
    setModelId('');
    setIssues([]);
    setForm(f => ({ ...f, deviceBrand: value === OTHER ? '' : value, deviceModel: '', issue: '' }));
  }

  async function pickModel(id) {
    setModelId(id);
    setIssues([]);
    const m = models.find(x => String(x.id) === id);
    setForm(f => ({ ...f, deviceModel: m ? m.model : '', issue: '' }));
    if (!id) return;
    try {
      setIssues(await api(`/api/public/repair-prices/models/${id}`));
    } catch (e) {
      say(e.message, false);
    }
  }

  async function submit(ev) {
    ev.preventDefault();
    // The missing fields are already highlighted in red (formValidation.js); say what to do.
    if (Object.values(form).some(v => !v.trim()) || !date) {
      say('Please fill in the fields marked in red.', false);
      return;
    }
    if (!slot) {
      say(slots?.some(s => s.available)
        ? 'Please choose a time.'
        : 'No times are left on this day. Please choose another date.', false);
      return;
    }
    setBusy(true);
    try {
      const a = await api('/api/public/appointments', send('POST', { ...form, date, time: slot }));
      say('', true);
      setBooked(a);
      window.scrollTo(0, 0);
    } catch (e) {
      say(e.message, false);
      loadSlots(date);
    } finally {
      setBusy(false);
    }
  }

  function bookAnother() {
    setForm(EMPTY);
    setBrandChoice('');
    setModelId('');
    setIssues([]);
    setDate('');
    setSlots(null);
    setSlot('');
    setBooked(null);
  }

  async function cancelBooking(ev) {
    ev.preventDefault();
    try {
      const a = await api('/api/public/appointments/cancel',
        send('POST', { id: Number(cancel.id), phone: cancel.phone }));
      say(`Booking ${a.id} for ${longDate(a.appointmentDate)} at ${hhmm(a.slotTime)} has been cancelled.`, true);
      setCancel({ id: '', phone: '' });
      if (date) loadSlots(date);
    } catch (e) {
      say(e.message, false);
    }
  }

  const days = info ? info.days.map(d => d.charAt(0) + d.slice(1).toLowerCase()).join(', ') : '';

  return (
    <>
      {booked ? (
        <section className="card confirm-card" aria-label="Booking confirmation">
          <span className="confirm-tick"><CheckIcon width={30} height={30} /></span>
          <h2>Your appointment is booked</h2>
          <p className="confirm-number">Booking number <strong>{booked.id}</strong></p>
          <p className="muted">Keep this number if you need to cancel.</p>
          {info?.whatsappNotifications && <p>A confirmation is being sent to your WhatsApp.</p>}
          <div className="confirm-details">
            <p><strong>{longDate(booked.appointmentDate)}</strong> at <strong>{hhmm(booked.slotTime)}</strong></p>
            <p>{booked.customerName} - {booked.deviceBrand} {booked.deviceModel}<br />{booked.issue}</p>
          {booked.estimatedPrice != null && (
            <p>Estimated price: <strong>Rs {price(booked.estimatedPrice)}</strong>. The final price is confirmed after the phone is checked.</p>
          )}
          </div>
          <div className="actions">
            <WhatsAppButton text={`Hi, I have booked repair appointment #${booked.id} for ${longDate(booked.appointmentDate)}`
              + ` at ${hhmm(booked.slotTime)} (${booked.deviceBrand} ${booked.deviceModel}: ${booked.issue}).`}>
              Send to the shop on WhatsApp
            </WhatsAppButton>
            <button type="button" className="secondary" onClick={bookAnother}>Book another appointment</button>
          </div>
        </section>
      ) : (
        <section className="card" aria-label="Book an appointment">
          <h2>Book a repair appointment</h2>
          {info && (
            <p>
              Open {hhmm(info.open)} to {hhmm(info.close)} on {days}. Each appointment is {info.slotMinutes} minutes.
              {info.whatsappNotifications && ' We will send your confirmation on WhatsApp to the number you enter.'}
            </p>
          )}
          <form className="stack" onSubmit={submit} noValidate>
            <div className="auto-grid">
              <label>Your name <input value={form.customerName} onChange={set('customerName')} required maxLength={100} autoComplete="name" /></label>
              <label>WhatsApp / phone number <input type="tel" value={form.phone} onChange={set('phone')} required maxLength={30} autoComplete="tel" /></label>
              <label>Device brand
                <select value={brandChoice} onChange={ev => pickBrand(ev.target.value)} required>
                  <option value="">Select brand</option>
                  {brands.map(b => <option key={b} value={b}>{b}</option>)}
                  <option value={OTHER}>Other (not listed)</option>
                </select>
              </label>
              {brandChoice === OTHER ? (
                <>
                  <label>Brand name <input value={form.deviceBrand} onChange={set('deviceBrand')} required maxLength={50} placeholder="e.g. Nokia" /></label>
                  <label>Device model <input value={form.deviceModel} onChange={set('deviceModel')} required maxLength={80} placeholder="e.g. G42" /></label>
                </>
              ) : (
                <label>Device model
                  <select value={modelId} onChange={ev => pickModel(ev.target.value)} required disabled={!brandChoice}>
                    <option value="">Select model</option>
                    {modelsOfBrand.map(m => <option key={m.id} value={m.id}>{m.model}</option>)}
                  </select>
                </label>
              )}
            </div>
            {brandChoice === OTHER ? (
              <label>What is the problem?
                <input value={form.issue} onChange={set('issue')} required maxLength={500} placeholder="e.g. Cracked screen" />
              </label>
            ) : (
              <label>What is the problem?
                <select value={form.issue} onChange={set('issue')} required disabled={!modelId}>
                  <option value="">Select problem</option>
                  {issues.map(i => (
                    <option key={i.issueId} value={i.issue}>{i.issue} - Rs {price(i.price)}</option>
                  ))}
                </select>
              </label>
            )}
            {selectedIssue && (
              <p>Estimated price: <strong>Rs {price(selectedIssue.price)}</strong>. The final price is confirmed after the phone is checked.</p>
            )}
            <label>Date
              <input type="date" value={date} onChange={ev => setDate(ev.target.value)} required
                min={info?.minDate} max={info?.maxDate} />
            </label>
            <fieldset className="slots" aria-live="polite">
              <legend>Available times</legend>
              {!slots && <div>Choose a date to see available times.</div>}
              {slots && !slots.some(s => s.available) && <p>No times left on this day. Please choose another date.</p>}
              {slots && (
                <div className="slot-grid">
                  {slots.map(s => (
                    <label key={s.time} className={`slot ${s.available ? '' : 'taken'}`}>
                      <input type="radio" name="slot" value={s.time} disabled={!s.available} required
                        checked={slot === s.time} onChange={() => setSlot(s.time)} />
                      <span>{hhmm(s.time)}</span>
                    </label>
                  ))}
                </div>
              )}
            </fieldset>
            <div><button type="submit" disabled={busy}>Book appointment</button></div>
          </form>
        </section>
      )}

      <section className="card" aria-label="Cancel a booking">
        <h2>Need to cancel?</h2>
        <form className="inline" onSubmit={cancelBooking}>
          <label>Booking number
            <input type="number" min="1" value={cancel.id} onChange={ev => setCancel(c => ({ ...c, id: ev.target.value }))} required />
          </label>
          <label>Phone number used to book
            <input type="tel" value={cancel.phone} onChange={ev => setCancel(c => ({ ...c, phone: ev.target.value }))} required />
          </label>
          <button type="submit" className="secondary">Cancel booking</button>
        </form>
      </section>
    </>
  );
}
