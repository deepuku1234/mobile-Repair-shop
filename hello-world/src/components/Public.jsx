import { Link, NavLink } from 'react-router-dom';
import { useShopInfo, describeDays } from '../shopInfo.js';
import { waLink } from '../whatsapp.js';
import { time12 } from '../booking/dates.js';
import Logo from './Logo.jsx';
import { BagIcon, ChatIcon, ClipboardIcon, HomeIcon, PhoneIcon, MapPinIcon } from './Icons.jsx';

/** tel: link for the shop's phone; falls back to the number as typed if it could not be parsed. */
export const telHref = shop => `tel:${shop.phoneLink ? `+${shop.phoneLink}` : String(shop.phone ?? '').replace(/[^\d+]/g, '')}`;

/**
 * Header for the customer pages: logo (back to the home page), the main links (wider screens only;
 * phones use the tab bar at the bottom) and a chat button.
 */
export function PublicHeader({ chatText }) {
  const shop = useShopInfo();
  const chat = waLink(shop.whatsapp, chatText ?? `Hi ${shop.name}, I have a question.`);
  return (
    <header className="site-header">
      <Link to="/" className="brand-link" aria-label={`${shop.name} home`}>
        <Logo name={shop.name} />
      </Link>
      <div className="header-end">
        <nav className="site-nav" aria-label="Main">
          <NavLink to="/book">Repair</NavLink>
          <NavLink to="/shop">Buy &amp; sell</NavLink>
        </nav>
        {chat && (
          <a className="header-chat" href={chat} target="_blank" rel="noopener noreferrer"
            aria-label="Chat with us on WhatsApp">
            <ChatIcon width={22} height={22} />
          </a>
        )}
      </div>
    </header>
  );
}

/** Tab bar fixed to the bottom of the screen on phones: Home, Repair, Buy & sell, Chat. */
export function BottomNav({ chatText }) {
  const shop = useShopInfo();
  const chat = waLink(shop.whatsapp, chatText ?? `Hi ${shop.name}, I have a question.`);
  return (
    <nav className="bottom-nav" aria-label="Main">
      <NavLink to="/" end><HomeIcon /> <span>Home</span></NavLink>
      <NavLink to="/book"><ClipboardIcon /> <span>Repair</span></NavLink>
      <NavLink to="/shop"><BagIcon /> <span>Buy &amp; sell</span></NavLink>
      {chat
        ? <a href={chat} target="_blank" rel="noopener noreferrer"><ChatIcon /> <span>Chat</span></a>
        : shop.phone && <a href={telHref(shop)}><PhoneIcon /> <span>Call</span></a>}
    </nav>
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
        {shop.open && <p>Open {days}, {time12(shop.open)} to {time12(shop.close)} IST</p>}
        {shop.phone && <p><PhoneIcon width={16} height={16} /> <a href={telHref(shop)}>{shop.phone}</a></p>}
        <p className="footer-staff">
          <Link to="/cancel">Cancel a booking</Link>
          <Link to="/login">Staff sign in</Link>
        </p>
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

/**
 * Page frame for customer pages: header, content, footer and the bottom tab bar.
 * fabText is the ready-typed WhatsApp message for the chat buttons on this page.
 */
export function PublicPage({ children, width, fabText }) {
  return (
    <div className="public-page">
      <PublicHeader chatText={fabText} />
      <main style={width ? { maxWidth: width } : undefined}>{children}</main>
      <PublicFooter />
      <BottomNav chatText={fabText} />
    </div>
  );
}
