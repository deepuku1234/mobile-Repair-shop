import { api, send } from './api.js';

/** Asks the server to send a 6-digit code on WhatsApp. purpose is 'BOOK' or 'CANCEL'. */
export const sendOtp = (phone, purpose, name) =>
  api('/api/public/otp/send', send('POST', { phone, purpose, name }));

/** Checks the code. Resolves to { token, expiresInSeconds } when it is correct. */
export const verifyOtp = (phone, purpose, code) =>
  api('/api/public/otp/verify', send('POST', { phone, purpose, code }));

/** "+919876543210" -> "+91 ••••• ••210": enough to recognise the number, not enough to read it out. */
export function maskPhone(phone) {
  const digits = String(phone ?? '').replace(/\D/g, '');
  if (digits.length < 4) return '';
  const country = digits.length > 10 ? `+${digits.slice(0, digits.length - 10)} ` : '';
  return `${country}••••• ••${digits.slice(-3)}`;
}

/** The same mobile number written differently ("98765 43210" and "+91 98765-43210")? Compared on the last 10 digits. */
export function samePhone(a, b) {
  const last10 = s => String(s ?? '').replace(/\D/g, '').slice(-10);
  return last10(a).length >= 7 && last10(a) === last10(b);
}
