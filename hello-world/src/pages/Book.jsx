import { useCallback, useEffect, useMemo, useRef, useState } from 'react';
import { useSearchParams } from 'react-router-dom';
import { api, send } from '../api.js';
import { FlashProvider, useFlash } from '../Flash.jsx';
import { price } from '../format.js';
import { PublicPage } from '../components/Public.jsx';
import { describeDays, useShopInfo } from '../shopInfo.js';
import Confirmation from '../booking/Confirmation.jsx';
import DetailsStep from '../booking/DetailsStep.jsx';
import DeviceStep from '../booking/DeviceStep.jsx';
import IssueStep from '../booking/IssueStep.jsx';
import TimeStep from '../booking/TimeStep.jsx';
import { openDays, shortDate, time12 } from '../booking/dates.js';
import { useOtp } from '../useOtp.jsx';
import { forgetCustomer, loadCustomer, saveCustomer, saveLastBooking } from '../booking/remember.js';

const STEPS = ['Phone', 'Problem', 'When', 'You'];
const PICKUP = 'PICKUP';
const VISIT = 'VISIT';

/** Step headings. Step 3 depends on whether the shop collects the phone or the customer brings it. */
function stepTitle(step, delivery) {
  if (step === 3) return delivery === PICKUP ? 'When should we pick up your phone?' : 'When will you visit the shop?';
  return ['Which phone needs repair?', 'What is wrong with it?', '', 'Your details'][step - 1];
}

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
  // How the phone reaches the shop. Pickup is the default; the customer can switch to a shop visit.
  const [delivery, setDelivery] = useState(PICKUP);
  const otp = useOtp();
  // Brand tapped on the home page (/book?brand=Samsung): step 1 starts filtered to it.
  const [params] = useSearchParams();
  const startBrand = params.get('brand') ?? '';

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

  async function submit({ name, phone, remember, address }) {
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
        serviceType: delivery,
        ...(delivery === PICKUP ? {
          // Blank fields are sent as null: with a saved location the address and pincode may be left empty.
          pickupAddress: address.line || null, pickupLandmark: address.landmark || null,
          pickupPincode: address.pincode || null,
          // The exact spot from the phone, when the customer shared it (optional).
          ...(address.spot ? {
            pickupLat: Number(address.spot.lat.toFixed(6)),
            pickupLng: Number(address.spot.lng.toFixed(6)),
            pickupAccuracyM: address.spot.accuracy,
          } : {}),
        } : {}),
      }));
      // A remembered address is kept even when this booking is a shop visit, ready for next time.
      // The spot is not remembered: it belongs to this pickup only.
      const rememberedAddress = address ? { line: address.line, landmark: address.landmark, pincode: address.pincode } : null;
      const saved = { name, phone, address: delivery === PICKUP ? rememberedAddress : customer.address };
      if (remember) saveCustomer(saved); else forgetCustomer();
      setCustomer(remember ? saved : {});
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
          <h2 className="step-title" tabIndex={-1} ref={headingRef}>{stepTitle(step, delivery)}</h2>
          {step === 1 && openingLine && <p className="muted">{openingLine} It takes about a minute.</p>}

          <Summary step={step} device={device} issue={issue} date={date} slot={slot} delivery={delivery} onGo={setStep} />

          {step === 3 && <DeliveryChoice value={delivery} onChange={setDelivery} shop={shop} />}

          {step === 1 && <DeviceStep models={models} onPick={pickDevice} initialBrand={startBrand} />}
          {step === 2 && device && (
            <IssueStep device={device} issues={issues} selected={issue} onSelect={setIssue}
              onNext={() => setStep(3)} onBack={() => setStep(1)} />
          )}
          {step === 3 && (
            <TimeStep days={days} today={info?.minDate} date={date} slots={slots} slot={slot}
              earliest={earliest} onDate={chooseDate} onSlot={setSlot} pickup={delivery === PICKUP}
              onNext={() => setStep(4)} onBack={() => setStep(2)} />
          )}
          {step === 4 && (
            <DetailsStep initial={customer} countryCode={shop.defaultCountryCode}
              whatsappOn={Boolean(info?.whatsappNotifications)} busy={busy} pickup={delivery === PICKUP}
              onSubmit={submit} onBack={() => setStep(3)}
              onForget={() => { forgetCustomer(); setCustomer({}); }} />
          )}
        </section>
      )}

      {/* Cancelling lives on its own page (/cancel) so people booking are not shown a cancel form. */}
      {otp.dialog}
    </>
  );
}

/** Pickup from the customer's address, or a visit to the shop. Two big cards; the chosen one is green. */
function DeliveryChoice({ value, onChange, shop }) {
  const options = [
    { id: PICKUP, icon: '\u{1F6F5}', title: 'Pick up from my place',
      text: 'Our pickup partner collects the phone from your doorstep.' },
    { id: VISIT, icon: '\u{1F3EA}', title: 'I will visit the shop',
      text: shop.address ? `Bring the phone to ${shop.address}.` : 'Bring the phone to the shop yourself.' },
  ];
  return (
    <fieldset className="choice-grid delivery-choice">
      <legend className="sr-only">How should the phone reach us?</legend>
      {options.map(o => (
        <label key={o.id} className="choice">
          <input type="radio" name="delivery" value={o.id} checked={value === o.id} onChange={() => onChange(o.id)} />
          <span className="choice-body">
            <span className="choice-icon" aria-hidden="true">{o.icon}</span>
            <span className="choice-name">{o.title}</span>
            <span className="choice-note">{o.text}</span>
          </span>
        </label>
      ))}
    </fieldset>
  );
}

/** "Step 2 of 4" with a bar and the four step names. */
function Progress({ step }) {
  return (
    <div className="progress-wrap">
      <div className="progress-head">
        <p className="progress-title">Book your repair</p>
        <p className="progress-text">Step {step} of {STEPS.length}</p>
      </div>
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
function Summary({ step, device, issue, date, slot, delivery, onGo }) {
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
    const how = delivery === PICKUP ? 'Pickup' : 'Shop visit';
    items.push({ key: 'time', text: `${how} \u00B7 ${shortDate(date)}, ${time12(slot)}`, go: 3 });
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

