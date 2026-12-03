import { useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import { api } from '../api.js';
import { price, GRADE_LABELS } from '../format.js';
import { useShopInfo } from '../shopInfo.js';
import { PublicPage, WhatsAppButton, telHref } from '../components/Public.jsx';
import HeroPhones from '../components/HeroPhones.jsx';
import {
  ArrowRightIcon, BagIcon, BellIcon, MapPinIcon, PhoneIcon, RupeeIcon, ShieldCheckIcon,
  TagIcon, WrenchIcon,
} from '../components/Icons.jsx';

const SERVICES = [
  { to: '/book', Icon: WrenchIcon, title: 'Mobile repair', text: 'Battery, charging, speaker, camera and more.' },
  { to: '/shop', Icon: BagIcon, title: 'Buy a phone', text: 'Checked second-hand phones.', cta: 'See phones' },
  { to: '/shop#sell', Icon: TagIcon, title: 'Sell your dead or broken phone', text: 'Not working or badly damaged? Get an offer from the shop.', cta: 'Get an offer' },
];

const REASONS = [
  { Icon: ShieldCheckIcon, text: 'Display quality inspection before handover' },
  { Icon: RupeeIcon, text: 'See the repair price before you book' },
  { Icon: BellIcon, text: 'Repair status updates on WhatsApp' },
];

/** The customer home page: display repair first, then services, reasons and contact. */
export default function Home() {
  const shop = useShopInfo();
  const [phones, setPhones] = useState(null);

  useEffect(() => {
    api('/api/public/used-phones').then(list => setPhones(list.slice(0, 3))).catch(() => setPhones([]));
  }, []);

  const hasContact = Boolean(shop.address || shop.phone || shop.whatsapp || shop.mapUrl);

  return (
    <PublicPage width={960}>
      <section className="hero" aria-labelledby="hero-title">
        <p className="hero-eyebrow">Professional display replacement</p>
        <h1 id="hero-title">Broken screen?<span className="hero-accent">We&apos;ve got you.</span></h1>
        <p className="hero-tagline">Quality display replacement for iPhone, Samsung, Redmi, Vivo, Oppo and more.</p>
        <HeroPhones />
        <Link to="/book" className="btn btn-primary btn-lg hero-cta">
          Replace my display <ArrowRightIcon />
        </Link>
        <p className="hero-points">Easy booking &middot; Price before you book &middot; Quality checked</p>
      </section>

      <section className="home-block" aria-labelledby="services-title">
        <h2 id="services-title">What do you need today?</h2>
        <div className="service-grid">
          {SERVICES.map(({ to, Icon, title, text, cta = 'Book now' }) => (
            <Link key={title} to={to} className="service-card">
              <span className="service-icon"><Icon width={26} height={26} /></span>
              <span className="service-title">{title}</span>
              <span className="service-text">{text}</span>
              <span className="service-cta">{cta} <ArrowRightIcon width={16} height={16} /></span>
            </Link>
          ))}
        </div>
      </section>

      <section className="home-block" aria-labelledby="why-title">
        <h2 id="why-title">Why choose {shop.name}?</h2>
        <ul className="why-list">
          {REASONS.map(({ Icon, text }) => (
            <li key={text}><Icon width={20} height={20} /> <span>{text}</span></li>
          ))}
        </ul>
        <Link to="/book" className="other-repairs">
          <span>
            <strong>Need other mobile repairs?</strong>
            <span className="muted">Motherboard, battery, charging and other repair services.</span>
          </span>
          <span className="other-link">Explore all repair services <ArrowRightIcon width={16} height={16} /></span>
        </Link>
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

      {/* Opening hours are in the footer (on every page), so this card only has the contact details.
          With none of them set, the card is left out rather than shown empty. */}
      {hasContact && (
      <section className="card contact-card" aria-label="Visit or contact us">
        <h2>Visit or contact us</h2>
        {(shop.address || shop.phone) && (
          <ul className="contact-list">
            {shop.address && <li><MapPinIcon /> <span>{shop.address}</span></li>}
            {shop.phone && <li><PhoneIcon /> <span>{shop.phone}</span></li>}
          </ul>
        )}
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
      )}
    </PublicPage>
  );
}
