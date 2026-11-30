import { useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import { api } from '../api.js';
import { hhmm, price, GRADE_LABELS } from '../format.js';
import { describeDays, isOpenNow, useShopInfo } from '../shopInfo.js';
import { PublicPage, WhatsAppButton, telHref } from '../components/Public.jsx';
import { LogoMark } from '../components/Logo.jsx';
import { ArrowRightIcon, BagIcon, ClockIcon, MapPinIcon, PhoneIcon, TagIcon, WrenchIcon } from '../components/Icons.jsx';

const ACTIONS = [
  { to: '/book', Icon: WrenchIcon, title: 'Book a repair', text: 'Pick a time that suits you. See the price before you come.' },
  { to: '/shop', Icon: BagIcon, title: 'Buy a phone', text: 'Checked second-hand phones with honest condition grades.' },
  { to: '/shop#sell', Icon: TagIcon, title: 'Sell your phone', text: 'Tell us about it and get an offer from the shop.' },
];

/** The customer home page: who the shop is, what you can do, and how to reach it. */
export default function Home() {
  const shop = useShopInfo();
  const [phones, setPhones] = useState(null);
  const [now, setNow] = useState(() => new Date());

  useEffect(() => {
    api('/api/public/used-phones').then(list => setPhones(list.slice(0, 3))).catch(() => setPhones([]));
  }, []);

  // Keep "Open now / Closed" right if the page stays open across opening or closing time.
  useEffect(() => {
    const t = setInterval(() => setNow(new Date()), 60_000);
    return () => clearInterval(t);
  }, []);

  const open = isOpenNow(shop, now);
  const days = describeDays(shop.days);

  return (
    <PublicPage width={960}>
      <section className="hero">
        <LogoMark size={56} />
        <h1>{shop.name}</h1>
        {shop.tagline && <p className="hero-tagline">{shop.tagline}</p>}
        {open !== null && (
          <p className={`status-pill ${open ? 'is-open' : 'is-closed'}`}>
            <span className="dot" aria-hidden="true" />
            {open ? `Open now, until ${hhmm(shop.close)}` : 'Closed now'}
          </p>
        )}
        <div className="hero-actions">
          <Link to="/book" className="btn btn-primary btn-lg">Book a repair</Link>
          <WhatsAppButton className="btn-lg" text={`Hi ${shop.name}, I have a question.`} />
        </div>
      </section>

      <section className="action-grid" aria-label="What would you like to do?">
        {ACTIONS.map(({ to, Icon, title, text }) => (
          <Link key={title} to={to} className="action-card">
            <span className="action-icon"><Icon width={26} height={26} /></span>
            <span className="action-body">
              <span className="action-title">{title}</span>
              <span className="action-text">{text}</span>
            </span>
            <ArrowRightIcon className="action-arrow" />
          </Link>
        ))}
      </section>

      {phones && phones.length > 0 && (
        <section className="card" aria-label="Latest phones for sale">
          <div className="section-head">
            <h2>Latest phones for sale</h2>
            <Link to="/shop" className="more-link">See all <ArrowRightIcon width={16} height={16} /></Link>
          </div>
          <div className="mini-phones">
            {phones.map(p => (
              <Link key={p.id} to="/shop" className="mini-phone">
                {p.photoIds?.length
                  ? <img src={`/api/public/photos/${p.photoIds[0]}`} alt="" loading="lazy" />
                  : <span className="no-photo">No photo yet</span>}
                <span className="mini-title">{p.brand} {p.model}</span>
                <span className="mini-meta">
                  <span className="price">Rs {price(p.price)}</span>
                  <span className="badge">{GRADE_LABELS[p.conditionGrade] || p.conditionGrade}</span>
                </span>
              </Link>
            ))}
          </div>
        </section>
      )}

      <section className="card contact-card" aria-label="Visit or contact us">
        <h2>Visit or contact us</h2>
        <ul className="contact-list">
          {shop.open && (
            <li><ClockIcon /> <span>{days}<br /><strong>{hhmm(shop.open)} to {hhmm(shop.close)}</strong></span></li>
          )}
          {shop.address && <li><MapPinIcon /> <span>{shop.address}</span></li>}
          {shop.phone && <li><PhoneIcon /> <span>{shop.phone}</span></li>}
        </ul>
        <div className="contact-actions">
          {shop.phone && <a className="btn btn-outline" href={telHref(shop)}><PhoneIcon /> <span>Call us</span></a>}
          <WhatsAppButton text={`Hi ${shop.name}, I have a question.`}>WhatsApp</WhatsAppButton>
          {shop.mapUrl && (
            <a className="btn btn-outline" href={shop.mapUrl} target="_blank" rel="noopener noreferrer">
              <MapPinIcon /> <span>Directions</span>
            </a>
          )}
        </div>
      </section>
    </PublicPage>
  );
}
