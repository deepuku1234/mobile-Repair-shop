import { useCallback, useEffect, useMemo, useRef, useState } from 'react';
import { api, send } from '../api.js';
import { FlashProvider, useFlash } from '../Flash.jsx';
import { hhmm, longDate, price } from '../format.js';
import { PublicPage } from '../components/Public.jsx';
import { describeDays, useShopInfo } from '../shopInfo.js';
import Confirmation from '../booking/Confirmation.jsx';
import DetailsStep from '../booking/DetailsStep.jsx';
import DeviceStep from '../booking/DeviceStep.jsx';
import IssueStep from '../booking/IssueStep.jsx';
import TimeStep from '../booking/TimeStep.jsx';
import { openDays, shortDate, time12 } from '../booking/dates.js';
import { useOtp } from '../useOtp.jsx';
import {
  forgetCustomer, forgetLastBooking, loadCustomer, loadLastBooking, saveCustomer, saveLastBooking,
} from '../booking/remember.js';

const STEPS = ['Phone', 'Problem', 'Time', 'You'];
const TITLES = ['Which phone needs repair?', 'What is wrong with it?', 'Pick a day and time', 'Your details'];

export default function Book() {
  return (
    <PublicPage width={760} fabText="Hi, I have a question about a repair.">
      <FlashProvider>
        <BookFlow />
      </FlashProvider>
    </PublicPage>
  );
}

function BookFlow() {
  const { say } = useFlash();
  const shop = useShopInfo();
  const [info, setInfo] = useState(null);
  const [models, setModels] = useState(null);
  const [step, setStep] = useState(1);
  const [device, setDevice] = useState(null);   // { brand, model, modelId }
  const [issues, setIssues] = useState(null);   // null while loading
  const [issue, setIssue] = useState(null);     // { name, price, custom }
  const [date, setDate] = useState('');
  const [slot, setSlot] = useState('');
  const [slots, setSlots] = useState(null);
  const [earliest, setEarliest] = useState(undefined); // undefined: not looked up yet, null: none found
  const [booked, setBooked] = useState(null);
  const [busy, setBusy] = useState(false);
  const [customer, setCustomer] = useState(loadCustomer);
  const otp = useOtp();

  const headingRef = useRef(null);
  const slotRequest = useRef(0);
  const firstStep = useRef(true);

  const days = useMemo(() => openDays(info), [info]);

  useEffect(() => {
    api('/api/public/booking-info').then(setInfo).catch(e => say(e.message, false));
    api('/api/public/repair-prices/models').then(setModels).catch(() => setModels([]));
  }, [say]);

  // Move to the top and read out the new step's heading whenever the step changes.
  useEffect(() => {
    if (firstStep.current) { firstStep.current = false; return; }
    window.scrollTo(0, 0);
    headingRef.current?.focus({ preventScroll: true });
  }, [step]);

  const loadSlots = useCallback(async d => {
    const request = ++slotRequest.current;
    setSlots(null);
    try {
      const list = await api(`/api/public/slots?date=${encodeURIComponent(d)}`);
      if (request === slotRequest.current) setSlots(list);
    } catch (e) {
      if (request === slotRequest.current) { setSlots([]); say(e.message, false); }
    }
  }, [say]);

  // Entering the time step for the first time: find the earliest free time and start on that day.
  useEffect(() => {
    if (step !== 3 || earliest !== undefined || !info) return undefined;
    let alive = true;
    (async () => {
      let found = null;
      try {
        for (const d of days.slice(0, 7)) {
          const list = await api(`/api/public/slots?date=${encodeURIComponent(d)}`);
          const free = list.find(s => s.available);
          if (free) { found = { date: d, time: free.time, list }; break; }
        }
      } catch {
        found = null;
      }
      if (!alive) return;
      setEarliest(found ? { date: found.date, time: found.time } : null);
      if (found && !date) {
        setDate(found.date);
        setSlots(found.list);
      }
    })();
    return () => { alive = false; };
  }, [step, earliest, info, days, date]);

  // Opening the step with a day already chosen (coming back to it) shows that day's times.
  useEffect(() => {
    if (step === 3 && date && slots === null) loadSlots(date);
  }, [step, date, slots, loadSlots]);

  async function pickDevice(chosen) {
    setDevice(chosen);
    setIssue(null);
    setIssues(null);
    setStep(2);
    if (chosen.modelId === null) { setIssues([]); return; }
    try {
      setIssues(await api(`/api/public/repair-prices/models/${chosen.modelId}`));
    } catch (e) {
      setIssues([]);
      say(e.message, false);
    }
  }

  // Clearing the times makes the effect above load the new day's times.
  function chooseDate(d, time = '') {
    setDate(d);
    setSlot(time);
    setSlots(null);
  }

  async function submit({ name, phone, remember }) {
    setBusy(true);
    try {
      // When the shop has verification switched on, prove the number is theirs with a WhatsApp code first.
      let otpToken = null;
      if (info?.otpRequired) {
        otpToken = await otp.ask(phone, 'BOOK', name);
        if (!otpToken) return; // they closed the code box: nothing is booked
      }
      const a = await api('/api/public/appointments', send('POST', {
        customerName: name, phone,
        deviceBrand: device.brand, deviceModel: device.model, issue: issue.name.trim(),
        date, time: slot, otpToken,
      }));
      if (remember) saveCustomer({ name, phone }); else forgetCustomer();
      setCustomer(remember ? { name, phone } : {});
      saveLastBooking({ id: a.id, phone });
      say('', true);
      setBooked(a);
      window.scrollTo(0, 0);
    } catch (e) {
      say(e.message, false);
      // The server no longer accepts the saved verification: ask for a fresh code next time.
      if (/verif/i.test(e.message)) otp.forget();
      // The day or time was the problem: send the person back to pick another.
      if (/time|date|passed|closed|ahead/i.test(e.message)) { setSlot(''); setSlots(null); setStep(3); }
    } finally {
      setBusy(false);
    }
  }

  function bookAnother() {
    setBooked(null);
    setDevice(null);
    setIssue(null);
    setIssues(null);
    setDate('');
    setSlot('');
    setSlots(null);
    setEarliest(undefined);
    setStep(1);
  }

  const openingLine = info
    ? `Open ${time12(`${info.open}`)} to ${time12(`${info.close}`)}, ${describeDays(info.days)}.`
    : '';

  return (
    <>
      {booked ? (
        <Confirmation booked={booked} shop={shop} info={info} onAnother={bookAnother} />
      ) : (
        <section className="card" aria-label="Book a repair appointment">
          <Progress step={step} />
          <h2 className="step-title" tabIndex={-1} ref={headingRef}>{TITLES[step - 1]}</h2>
          {step === 1 && openingLine && <p className="muted">{openingLine} It takes about a minute.</p>}

          <Summary step={step} device={device} issue={issue} date={date} slot={slot} onGo={setStep} />

          {step === 1 && <DeviceStep models={models} onPick={pickDevice} />}
          {step === 2 && device && (
            <IssueStep device={device} issues={issues} selected={issue} onSelect={setIssue}
              onNext={() => setStep(3)} onBack={() => setStep(1)} />
          )}
          {step === 3 && (
            <TimeStep days={days} today={info?.minDate} date={date} slots={slots} slot={slot}
              earliest={earliest} onDate={chooseDate} onSlot={setSlot}
              onNext={() => setStep(4)} onBack={() => setStep(2)} />
          )}
          {step === 4 && (
            <DetailsStep initial={customer} countryCode={shop.defaultCountryCode}
              whatsappOn={Boolean(info?.whatsappNotifications)} busy={busy}
              onSubmit={submit} onBack={() => setStep(3)}
              onForget={() => { forgetCustomer(); setCustomer({}); }} />
          )}
        </section>
      )}

      {/* The key makes a fresh booking reload the remembered number into this form. */}
      <CancelCard key={booked ? booked.id : 'none'} otpRequired={Boolean(info?.otpRequired)} />

      {otp.dialog}
    </>
  );
}

/** "Step 2 of 4" with a bar and the four step names. */
function Progress({ step }) {
  return (
    <div className="progress-wrap">
      <p className="progress-text">Step {step} of {STEPS.length}</p>
      <div className="progress" role="progressbar" aria-valuemin={1} aria-valuemax={STEPS.length}
        aria-valuenow={step} aria-label={`Step ${step} of ${STEPS.length}: ${STEPS[step - 1]}`}>
        <span style={{ width: `${(step / STEPS.length) * 100}%` }} />
      </div>
      <ol className="steps" aria-hidden="true">
        {STEPS.map((name, i) => (
          <li key={name} className={i + 1 < step ? 'done' : i + 1 === step ? 'current' : ''}>{name}</li>
        ))}
      </ol>
    </div>
  );
}

/** What has been chosen so far, each with a way to change it. */
function Summary({ step, device, issue, date, slot, onGo }) {
  const items = [];
  if (device && step > 1) {
    items.push({ key: 'device', text: `${device.brand} ${device.model}`, go: 1 });
  }
  if (issue && issue.name.trim() && step > 2) {
    items.push({
      key: 'issue',
      text: issue.custom ? issue.name.trim() : `${issue.name} \u00B7 Rs ${price(issue.price)}`,
      go: 2,
    });
  }
  if (date && slot && step > 3) {
    items.push({ key: 'time', text: `${shortDate(date)}, ${time12(slot)}`, go: 3 });
  }
  if (items.length === 0) return null;
  return (
    <ul className="summary" aria-label="Your choices so far">
      {items.map(i => (
        <li key={i.key}>
          <span>{i.text}</span>
          <button type="button" className="link-button" onClick={() => onGo(i.go)}>Change</button>
        </li>
      ))}
    </ul>
  );
}

/** Cancel with the booking number and phone. Filled in automatically on the phone that made the booking. */
function CancelCard({ otpRequired }) {
  const { say } = useFlash();
  const otp = useOtp();
  const [form, setForm] = useState(() => {
    const last = loadLastBooking();
    return { id: last.id ? String(last.id) : '', phone: last.phone ?? '' };
  });
  const [busy, setBusy] = useState(false);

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
      say(`Booking ${a.id} for ${longDate(a.appointmentDate)} at ${hhmm(a.slotTime)} has been cancelled.`, true);
      forgetLastBooking();
      setForm({ id: '', phone: '' });
    } catch (e) {
      say(e.message, false);
      if (/verif/i.test(e.message)) otp.forget();
    } finally {
      setBusy(false);
    }
  }

  return (
    <section className="card" aria-label="Cancel a booking">
      <h2>Need to cancel?</h2>
      <form className="inline" onSubmit={cancelBooking}>
        <label>Booking number
          <input type="number" inputMode="numeric" min="1" value={form.id} required
            onChange={ev => setForm(f => ({ ...f, id: ev.target.value }))} />
        </label>
        <label>Phone number used to book
          <input type="tel" inputMode="tel" value={form.phone} required
            onChange={ev => setForm(f => ({ ...f, phone: ev.target.value }))} />
        </label>
        <button type="submit" className="secondary" disabled={busy}>Cancel booking</button>
      </form>
      {otp.dialog}
    </section>
  );
}
