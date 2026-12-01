import { useState } from 'react';
import { CheckIcon } from '../components/Icons.jsx';
import { toWhatsAppNumber } from '../whatsapp.js';

/**
 * Step 4: name and phone number. Each field is checked as the person leaves it and the problem is shown
 * right under the field. The number is where the WhatsApp confirmation goes, so it must be a real mobile
 * number. A returning customer's details are filled in for them.
 */
export default function DetailsStep({ initial, countryCode, whatsappOn, busy, onSubmit, onBack, onForget }) {
  const [name, setName] = useState(initial.name ?? '');
  const [phone, setPhone] = useState(initial.phone ?? '');
  const [remember, setRemember] = useState(true);
  const [touched, setTouched] = useState({ name: false, phone: false });

  const returning = Boolean(initial.name || initial.phone);
  const whatsapp = toWhatsAppNumber(phone, countryCode);
  const errors = {
    name: name.trim().length < 2 ? 'Please enter your name.' : '',
    phone: !phone.trim()
      ? 'Please enter your mobile number.'
      : !whatsapp ? 'That does not look like a mobile number. Check the digits.' : '',
  };
  const show = field => touched[field] && errors[field];

  function submit(ev) {
    ev.preventDefault();
    setTouched({ name: true, phone: true });
    const fields = ev.currentTarget.elements;
    if (errors.name) { fields.namedItem('name').focus(); return; }
    if (errors.phone) { fields.namedItem('phone').focus(); return; }
    onSubmit({ name: name.trim(), phone: `+${whatsapp}`, remember });
  }

  return (
    <form className="stack" onSubmit={submit} noValidate>
      {returning && (
        <p className="welcome-back">
          Welcome back{name ? `, ${name.split(' ')[0]}` : ''}! We filled in your details.{' '}
          <button type="button" className="link-button"
            onClick={() => { setName(''); setPhone(''); setTouched({ name: false, phone: false }); onForget(); }}>
            Not you?
          </button>
        </p>
      )}

      <label>Your name
        <input name="name" value={name} onChange={ev => setName(ev.target.value)}
          onBlur={() => setTouched(t => ({ ...t, name: true }))}
          maxLength={100} autoComplete="name" placeholder="e.g. Rahul Sharma"
          aria-invalid={show('name') ? true : undefined} aria-describedby={show('name') ? 'name-err' : undefined} />
        {show('name') && <span className="field-error" id="name-err" role="alert">{errors.name}</span>}
      </label>

      <label>Mobile number
        <input name="phone" type="tel" inputMode="tel" value={phone} onChange={ev => setPhone(ev.target.value)}
          onBlur={() => setTouched(t => ({ ...t, phone: true }))}
          maxLength={30} autoComplete="tel" placeholder="e.g. 98765 43210"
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

      <label className="check">
        <input type="checkbox" checked={remember} onChange={ev => setRemember(ev.target.checked)} />
        <span>Remember my name and number on this phone for next time</span>
      </label>

      <div className="step-actions">
        <button type="submit" className="btn-lg" disabled={busy}>{busy ? 'Booking…' : 'Confirm booking'}</button>
        <button type="button" className="secondary" onClick={onBack} disabled={busy}>Back</button>
      </div>
    </form>
  );
}
