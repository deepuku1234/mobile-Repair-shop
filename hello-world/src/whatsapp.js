/**
 * WhatsApp "click to chat" links (https://wa.me/...). On a phone they open the WhatsApp app with
 * the message already typed; the person still presses send themselves.
 */

/** A link to chat with `number` (digits with country code), or null if there is no number. */
export function waLink(number, text) {
  if (!number) return null;
  const digits = String(number).replace(/\D/g, '');
  return `https://wa.me/${digits}${text ? `?text=${encodeURIComponent(text)}` : ''}`;
}

/**
 * Turns a customer's phone number as typed ("98000 11111", "+91 98000-11111", "098000 11111")
 * into WhatsApp form ("919800011111"). Null if it does not look like a phone number.
 */
export function toWhatsAppNumber(phone, countryCode = '91') {
  let digits = String(phone ?? '').replace(/\D/g, '');
  if (digits.startsWith('00')) digits = digits.slice(2);
  else if (digits.length === 11 && digits.startsWith('0')) digits = digits.slice(1);
  if (digits.length === 10) digits = countryCode + digits;
  return digits.length >= 11 && digits.length <= 15 ? digits : null;
}
