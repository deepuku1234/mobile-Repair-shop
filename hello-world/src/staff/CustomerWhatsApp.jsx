import { useShopInfo } from '../shopInfo.js';
import { toWhatsAppNumber, waLink } from '../whatsapp.js';
import { ChatIcon } from '../components/Icons.jsx';

/**
 * Small "WhatsApp" button that opens a chat with a customer, with `text` already typed.
 * Hidden if the customer's number does not look usable.
 */
export default function CustomerWhatsApp({ phone, text, label = 'WhatsApp' }) {
  const shop = useShopInfo();
  const href = waLink(toWhatsAppNumber(phone, shop.defaultCountryCode), text);
  if (!href) return null;
  return (
    <a className="btn btn-whatsapp btn-small" href={href} target="_blank" rel="noopener noreferrer">
      <ChatIcon width={16} height={16} /> <span>{label}</span>
    </a>
  );
}
