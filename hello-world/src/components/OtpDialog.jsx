import { useEffect, useId, useRef, useState } from 'react';
import { maskPhone, sendOtp, verifyOtp } from '../otp.js';
import { useShopInfo } from '../shopInfo.js';
import { telHref } from './Public.jsx';

/**
 * The pop-up where the customer types the 6-digit code sent to their WhatsApp. It slides up from the
 * bottom on a phone (see .dialog in styles.css) and is built on the native <dialog> element, so focus
 * handling and Esc to close come from the browser.
 *
 * The page that opened it has already asked the server to send the first code. This box checks the code,
 * and lets the person ask for another one after a short wait.
 *
 * @param {string}  phone          the number as the customer typed it
 * @param {string}  purpose        'BOOK' or 'CANCEL'
 * @param {string}  name           the customer's name, if known (only labels the contact in AiSensy)
 * @param {number}  resendSeconds  how long before another code may be requested
 * @param {string}  submitLabel    text of the main button, e.g. "Verify and book"
 * @param {Function} onVerified    called with (token, expiresInSeconds) once the code is correct
 * @param {Function} onClose       called when the person closes the box without verifying
 */
export default function OtpDialog({ phone, purpose, name, resendSeconds, submitLabel, onVerified, onClose }) {
  const ref = useRef(null);
  const inputRef = useRef(null);
  const titleId = useId();
  const shop = useShopInfo();
  const [code, setCode] = useState('');
  const [error, setError] = useState('');
  const [note, setNote] = useState('');
  const [busy, setBusy] = useState(false);
  const [wait, setWait] = useState(resendSeconds);

  useEffect(() => {
    const dialog = ref.current;
    dialog.showModal();
    inputRef.current?.focus();
    return () => { if (dialog.open) dialog.close(); };
  }, []);

  // Count down to the moment "Resend" can be used.
  useEffect(() => {
    if (wait <= 0) return undefined;
    const t = setTimeout(() => setWait(w => w - 1), 1000);
    return () => clearTimeout(t);
  }, [wait]);

  async function submit(ev) {
    ev.preventDefault();
    if (code.length !== 6) {
      setError('Enter the 6-digit code from WhatsApp.');
      inputRef.current?.focus();
      return;
    }
    setBusy(true);
    setError('');
    setNote('');
    try {
      const verified = await verifyOtp(phone, purpose, code);
      onVerified(verified.token, verified.expiresInSeconds);
    } catch (e) {
      setError(e.message);
      setCode('');
      inputRef.current?.focus();
    } finally {
      setBusy(false);
    }
  }

  async function resend() {
    setBusy(true);
    setError('');
    setNote('');
    try {
      const sent = await sendOtp(phone, purpose, name);
      setWait(sent.resendSeconds);
      setCode('');
      setNote('We sent you a new code. The old one no longer works.');
      inputRef.current?.focus();
    } catch (e) {
      setError(e.message);
    } finally {
      setBusy(false);
    }
  }

  return (
    <dialog ref={ref} className="dialog" aria-labelledby={titleId}
      onCancel={ev => { ev.preventDefault(); onClose(); }}
      onClick={ev => { if (ev.target === ref.current) onClose(); }}>
      <form className="dialog-panel stack" onSubmit={submit} noValidate>
        <div className="dialog-head">
          <h2 id={titleId}>{purpose === 'CANCEL' ? 'Confirm it is you' : 'Verify your number'}</h2>
          <button type="button" className="icon-button" aria-label="Close" onClick={onClose}>×</button>
        </div>

        <p>
          We sent a 6-digit code on WhatsApp to <strong>{maskPhone(phone)}</strong>.
          It works for 5 minutes. Tap <em>Copy code</em> in the message, then paste it here.
        </p>

        <label>6-digit code
          <input ref={inputRef} className="otp-input" name="code" value={code} inputMode="numeric"
            autoComplete="one-time-code" pattern="[0-9]*" maxLength={6} placeholder="••••••"
            aria-invalid={error ? true : undefined} aria-describedby={error ? 'otp-error' : undefined}
            onChange={ev => setCode(ev.target.value.replace(/\D/g, '').slice(0, 6))} />
        </label>

        {error && <p className="err" id="otp-error" role="alert">{error}</p>}
        {note && <p className="ok" role="status">{note}</p>}

        <div className="otp-resend">
          <button type="button" className="link-button" onClick={resend} disabled={busy || wait > 0}>
            {wait > 0 ? `Resend code in ${wait}s` : 'Resend code'}
          </button>
        </div>

        <p className="muted">
          Nothing arrived? Check that this number has WhatsApp.
          {shop.phone && <> Or call us on <a href={telHref(shop)}>{shop.phone}</a>.</>}
        </p>

        <div className="actions dialog-actions">
          <button type="button" className="secondary" onClick={onClose}>Cancel</button>
          <button type="submit" disabled={busy}>{busy ? 'Checking…' : submitLabel}</button>
        </div>
      </form>
    </dialog>
  );
}
