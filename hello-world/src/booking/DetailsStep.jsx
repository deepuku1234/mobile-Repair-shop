import { useState } from 'react';
import { CheckIcon, LocateIcon } from '../components/Icons.jsx';
import { toWhatsAppNumber } from '../whatsapp.js';

/** Indian pincode: 6 digits, not starting with 0. */
const PINCODE = /^[1-9][0-9]{5}$/;

/** A position worse than this (metres) is shown as approximate: a laptop or a phone indoors. */
const ROUGH_METRES = 100;

/** What to tell the customer when the browser could not give a position, by the browser's error code. */
const LOCATION_ERRORS = {
  1: 'Location is switched off for this site. You can allow it in your browser settings, or just type the address.',
  2: 'We could not work out where you are. Please type the address.',
  3: 'Finding your location took too long. Try again, or type the address.',
};

/** Opens a spot on Google Maps (free, no key needed). */
const mapsLink = (lat, lng) => `https://www.google.com/maps/search/?api=1&query=${lat},${lng}`;

/**
 * Step 4: name and phone number, plus the pickup address when the shop is collecting the phone. Each
 * field is checked as the person leaves it and the problem is shown right under the field. The number is
 * where the WhatsApp confirmation goes, so it must be a real mobile number. A returning customer's
 * details (including their last pickup address) are filled in for them.
 *
 * For a pickup the customer can also tap "Use my current location": the exact spot from their phone is
 * sent with the booking so the pickup person can open it on a map. It is optional and never replaces the
 * typed address.
 */
export default function DetailsStep({ initial, countryCode, whatsappOn, busy, pickup, onSubmit, onBack, onForget }) {
  const [name, setName] = useState(initial.name ?? '');
  const [phone, setPhone] = useState(initial.phone ?? '');
  const [line, setLine] = useState(initial.address?.line ?? '');
  const [landmark, setLandmark] = useState(initial.address?.landmark ?? '');
  const [pincode, setPincode] = useState(initial.address?.pincode ?? '');
  const [remember, setRemember] = useState(true);
  const [touched, setTouched] = useState({});
  // The spot from the phone, { lat, lng, accuracy } or null. Not remembered for next time: it is for this pickup only.
  const [spot, setSpot] = useState(null);
  const [locating, setLocating] = useState(false);
  const [locError, setLocError] = useState('');

  const returning = Boolean(initial.name || initial.phone);
  const whatsapp = toWhatsAppNumber(phone, countryCode);
  const pinDigits = pincode.replace(/\s/g, '');
  const errors = {
    name: name.trim().length < 2 ? 'Please enter your name.' : '',
    phone: !phone.trim()
      ? 'Please enter your mobile number.'
      : !whatsapp ? 'That does not look like a mobile number. Check the digits.' : '',
    // With a saved location the address is optional: what is typed is still checked, but may be left empty.
    line: !pickup || spot ? '' : line.trim().length < 10 ? 'Please enter the full address: house or flat, street and area.' : '',
    pincode: !pickup ? ''
      : !pinDigits ? (spot ? '' : 'Please enter the pincode.')
        : !PINCODE.test(pinDigits) ? 'Please enter a 6-digit pincode.' : '',
  };
  const show = field => touched[field] && errors[field];
  const blur = field => () => setTouched(t => ({ ...t, [field]: true }));

  function findMe() {
    setLocError('');
    if (!navigator.geolocation) {
      setLocError('This browser cannot share your location. Please type the address.');
      return;
    }
    setLocating(true);
    navigator.geolocation.getCurrentPosition(
      pos => {
        setSpot({ lat: pos.coords.latitude, lng: pos.coords.longitude, accuracy: Math.round(pos.coords.accuracy) });
        setLocating(false);
      },
      err => {
        setLocError(LOCATION_ERRORS[err.code] ?? LOCATION_ERRORS[2]);
        setLocating(false);
      },
      { enableHighAccuracy: true, timeout: 15000, maximumAge: 60000 },
    );
  }

  function submit(ev) {
    ev.preventDefault();
    setTouched({ name: true, phone: true, line: true, pincode: true });
    const fields = ev.currentTarget.elements;
    // Move to the first field with a problem, in the order they appear.
    const first = ['name', 'phone', 'line', 'pincode'].find(f => errors[f]);
    if (first) { fields.namedItem(first).focus(); return; }
    onSubmit({
      name: name.trim(), phone: `+${whatsapp}`, remember,
      address: pickup ? { line: line.trim(), landmark: landmark.trim(), pincode: pinDigits, spot } : null,
    });
  }

  function clearAll() {
    setName(''); setPhone(''); setLine(''); setLandmark(''); setPincode('');
    setSpot(null); setLocError('');
    setTouched({});
    onForget();
  }

  return (
    <form className="stack" onSubmit={submit} noValidate>
      {returning && (
        <p className="welcome-back">
          Welcome back{name ? `, ${name.split(' ')[0]}` : ''}! We filled in your details.{' '}
          <button type="button" className="link-button" onClick={clearAll}>Not you?</button>
        </p>
      )}

      <label>Your name
        <input name="name" value={name} onChange={ev => setName(ev.target.value)} onBlur={blur('name')}
          maxLength={100} autoComplete="name" placeholder="e.g. Rahul Sharma"
          aria-invalid={show('name') ? true : undefined} aria-describedby={show('name') ? 'name-err' : undefined} />
        {show('name') && <span className="field-error" id="name-err" role="alert">{errors.name}</span>}
      </label>

      <label>Mobile number
        <input name="phone" type="tel" inputMode="tel" value={phone} onChange={ev => setPhone(ev.target.value)}
          onBlur={blur('phone')} maxLength={30} autoComplete="tel" placeholder="e.g. 98765 43210"
          aria-invalid={show('phone') ? true : undefined}
          aria-describedby={show('phone') ? 'phone-err' : 'phone-hint'} />
        {show('phone')
          ? <span className="field-error" id="phone-err" role="alert">{errors.phone}</span>
          : (
            <span className="field-hint" id="phone-hint">
              {whatsapp && !errors.phone
                ? <><CheckIcon width={14} height={14} /> We&apos;ll use +{whatsapp}</>
                : whatsappOn
                  ? 'Your confirmation will arrive on this WhatsApp number.'
                  : 'The shop may call you on this number.'}
            </span>
          )}
      </label>

      {pickup && (
        <fieldset className="plain address-fields">
          <legend>Pickup address</legend>

          <div className="locate">
            {spot ? (
              <div className={`locate-saved${spot.accuracy > ROUGH_METRES ? ' rough' : ''}`} role="status">
                <p>
                  <CheckIcon width={16} height={16} /> <strong>Location saved</strong>
                  {spot.accuracy > ROUGH_METRES
                    ? ` (only about ${spot.accuracy} m accurate). Please check it on the map, or try again outdoors.`
                    : ` (about ${spot.accuracy} m accurate)`}
                </p>
                <p className="locate-links">
                  <a href={mapsLink(spot.lat, spot.lng)} target="_blank" rel="noopener noreferrer">Check on map</a>
                  <button type="button" className="link-button" onClick={() => setSpot(null)}>Remove</button>
                </p>
              </div>
            ) : (
              <button type="button" className="secondary locate-button" onClick={findMe} disabled={locating}>
                <LocateIcon /> {locating ? 'Finding your location…' : 'Use my current location'}
              </button>
            )}
            {locError && <p className="field-error" role="alert">{locError}</p>}
            <p className="field-hint">
              {spot
                ? 'The address below is now optional. A flat number or landmark still helps our pickup partner.'
                : 'Optional. Share your location and you can skip the address below.'}
            </p>
          </div>

          <label>House / flat, street and area{spot ? ' (optional)' : ''}
            <textarea name="line" rows={3} value={line} onChange={ev => setLine(ev.target.value)} onBlur={blur('line')}
              maxLength={300} autoComplete="street-address" placeholder="e.g. Flat 302, Sai Residency, MG Road, Indiranagar"
              aria-invalid={show('line') ? true : undefined} aria-describedby={show('line') ? 'line-err' : undefined} />
            {show('line') && <span className="field-error" id="line-err" role="alert">{errors.line}</span>}
          </label>
          <label>Landmark (optional)
            <input name="landmark" value={landmark} onChange={ev => setLandmark(ev.target.value)}
              maxLength={100} placeholder="e.g. Opposite City Hospital" />
          </label>
          <label>Pincode{spot ? ' (optional)' : ''}
            <input name="pincode" value={pincode} onChange={ev => setPincode(ev.target.value)} onBlur={blur('pincode')}
              inputMode="numeric" maxLength={7} autoComplete="postal-code" placeholder="e.g. 560038"
              aria-invalid={show('pincode') ? true : undefined}
              aria-describedby={show('pincode') ? 'pincode-err' : undefined} />
            {show('pincode') && <span className="field-error" id="pincode-err" role="alert">{errors.pincode}</span>}
          </label>
        </fieldset>
      )}

      <label className="check">
        <input type="checkbox" checked={remember} onChange={ev => setRemember(ev.target.checked)} />
        <span>Remember my details on this phone for next time</span>
      </label>

      <div className="step-actions">
        <button type="submit" className="btn-lg" disabled={busy}>
          {busy ? 'Booking…' : pickup ? 'Confirm pickup' : 'Confirm booking'}
        </button>
        <button type="button" className="secondary" onClick={onBack} disabled={busy}>Back</button>
      </div>
    </form>
  );
}
