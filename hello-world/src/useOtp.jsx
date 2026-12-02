import { useCallback, useRef, useState } from 'react';
import OtpDialog from './components/OtpDialog.jsx';
import { samePhone, sendOtp } from './otp.js';

/** How long before the server's own limit a saved verification is treated as used up. */
const SAFETY_SECONDS = 30;

/**
 * Lets a page ask "prove this number is yours" and carry on with the token.
 *
 *   const otp = useOtp();
 *   const token = await otp.ask(phone, 'BOOK', name);   // null if the person closed the box
 *   ...
 *   return <>{...}{otp.dialog}</>;                        // render the box somewhere in the page
 *
 * ask() sends the code, opens the box, and resolves with the token once the code is right. A verification
 * is remembered for the same number and purpose until it is about to run out, so someone making a second
 * booking straight after the first is not asked again. It throws if the code could not be sent (too many
 * requests, WhatsApp down), so the page can show the message.
 */
export function useOtp() {
  const [open, setOpen] = useState(null);
  const saved = useRef(null);

  const ask = useCallback(async (phone, purpose, name) => {
    const hit = saved.current;
    if (hit && hit.purpose === purpose && samePhone(hit.phone, phone) && Date.now() < hit.until) {
      return hit.token;
    }
    const sent = await sendOtp(phone, purpose, name);
    return new Promise(resolve => {
      setOpen({ phone, purpose, name, resendSeconds: sent.resendSeconds, resolve });
    });
  }, []);

  /** Forget the remembered verification, e.g. when the server says it has expired. */
  const forget = useCallback(() => { saved.current = null; }, []);

  const dialog = open && (
    <OtpDialog
      phone={open.phone} purpose={open.purpose} name={open.name} resendSeconds={open.resendSeconds}
      submitLabel={open.purpose === 'CANCEL' ? 'Verify and cancel' : 'Verify and book'}
      onVerified={(token, expiresInSeconds) => {
        saved.current = {
          phone: open.phone, purpose: open.purpose, token,
          until: Date.now() + Math.max(0, expiresInSeconds - SAFETY_SECONDS) * 1000,
        };
        setOpen(null);
        open.resolve(token);
      }}
      onClose={() => { setOpen(null); open.resolve(null); }} />
  );

  return { ask, forget, dialog };
}
