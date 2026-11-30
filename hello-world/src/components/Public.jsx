import { Link, NavLink } from 'react-router-dom';
import { useShopInfo, describeDays } from '../shopInfo.js';
import { waLink } from '../whatsapp.js';
import { hhmm } from '../format.js';
import Logo from './Logo.jsx';
import { ChatIcon, PhoneIcon, MapPinIcon } from './Icons.jsx';

/** tel: link for the shop's phone; falls back to the number as typed if it could not be parsed. */
export const telHref = shop => `tel:${shop.phoneLink ? `+${shop.phoneLink}` : String(shop.phone ?? '').replace(/[^\d+]/g, '')}`;

/** Header for the customer pages: logo (back to the home page) and the main links. */
export function PublicHeader() {
  const shop = useShopInfo();
  return (
    <header className="site-header">
      <Link to="/" className="brand-link" aria-label={`${shop.name} home`}>
        <Logo name={shop.name} />
      </Link>
      <nav className="site-nav" aria-label="Main">
        <NavLink to="/book">Repair</NavLink>
        <NavLink to="/shop">Buy &amp; sell</NavLink>
      </nav>
    </header>
  );
}

/** Footer for the customer pages: contact details, hours and the staff sign-in link. */
export function PublicFooter() {
  const shop = useShopInfo();
  const days = describeDays(shop.days);
  return (
    <footer className="site-footer">
      <div className="footer-inner">
        <Logo name={shop.name} size={28} />
        {shop.address && <p><MapPinIcon width={16} height={16} /> {shop.address}</p>}
        {shop.open && <p>Open {days}, {hhmm(shop.open)} to {hhmm(shop.close)}</p>}
        {shop.phone && <p><PhoneIcon width={16} height={16} /> <a href={telHref(shop)}>{shop.phone}</a></p>}
        <p className="footer-staff"><Link to="/login">Staff sign in</Link></p>
      </div>
    </footer>
  );
}

/**
 * "Chat on WhatsApp" button. Renders nothing when there is no number, so a missing setting
 * never shows a broken button. `number` defaults to the shop's own WhatsApp number.
 */
export function WhatsAppButton({ number, text, children = 'Chat on WhatsApp', className = '' }) {
  const shop = useShopInfo();
  const href = waLink(number === undefined ? shop.whatsapp : number, text);
  if (!href) return null;
  return (
    <a className={`btn btn-whatsapp ${className}`} href={href} target="_blank" rel="noopener noreferrer">
      <ChatIcon /> <span>{children}</span>
    </a>
  );
}

/** Round WhatsApp button that floats in the corner of the customer pages. */
export function WhatsAppFab({ text }) {
  const shop = useShopInfo();
  const href = waLink(shop.whatsapp, text ?? `Hi ${shop.name}, I have a question.`);
  if (!href) return null;
  return (
    <a className="wa-fab" href={href} target="_blank" rel="noopener noreferrer" aria-label="Chat with us on WhatsApp">
      <ChatIcon width={28} height={28} />
    </a>
  );
}

/** Page frame for customer pages: header, content, footer and the floating chat button. */
export function PublicPage({ children, width, fabText }) {
  return (
    <div className="public-page">
      <PublicHeader />
      <main style={width ? { maxWidth: width } : undefined}>{children}</main>
      <PublicFooter />
      <WhatsAppFab text={fabText} />
    </div>
  );
}
