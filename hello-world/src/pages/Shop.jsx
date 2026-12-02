import { useCallback, useEffect, useRef, useState } from 'react';
import { useLocation, useNavigate } from 'react-router-dom';
import { api, send } from '../api.js';
import { FlashProvider, useFlash } from '../Flash.jsx';
import { GRADE_LABELS, price } from '../format.js';
import { WhatsAppButton, PublicPage } from '../components/Public.jsx';

const STATUS_TEXT = {
  PENDING: 'Waiting for the shop to review it.',
  OFFERED: 'The shop has made an offer. Bring your phone in to agree and get paid.',
  PURCHASED: 'Completed. The shop bought this phone.',
  REJECTED: 'Sorry, the shop could not make an offer on this phone.',
  CANCELLED: 'This request was withdrawn.',
};

const EMPTY_SELL = {
  name: '', phone: '', brand: '', model: '', storage: '', conditionGrade: 'GOOD',
  imei: '', description: '', askingPrice: '',
};

export default function Shop() {
  return (
    <PublicPage width={960} fabText="Hi, I have a question about buying or selling a phone.">
      <FlashProvider>
        <ShopContent />
      </FlashProvider>
    </PublicPage>
  );
}

function ShopContent() {
  const { say } = useFlash();
  const [phones, setPhones] = useState(null);
  const [q, setQ] = useState('');
  const [maxPrice, setMaxPrice] = useState('');
  const [enquiry, setEnquiry] = useState(null); // { phone, name, phoneNo, message }
  const [sendingEnquiry, setSendingEnquiry] = useState(false);
  const [sell, setSell] = useState(EMPTY_SELL);
  const [sending, setSending] = useState(false);
  const [sellResult, setSellResult] = useState(null);
  const [lookup, setLookup] = useState({ id: '', phone: '' });
  const [lookupResult, setLookupResult] = useState(null);
  const enquiryRef = useRef(null);
  const resultRef = useRef(null);
  const { hash } = useLocation();
  const navigate = useNavigate();

  // One thing at a time: /shop shows the phones for sale, /shop#sell only the sell form
  // ("Sell your dead or broken phone" on the home page links there). The switch at the top changes view.
  const selling = hash === '#sell';
  function show(view) {
    navigate(view === 'sell' ? '/shop#sell' : '/shop', { replace: true });
    window.scrollTo(0, 0);
  }

  const loadCatalogue = useCallback(async () => {
    const params = new URLSearchParams();
    if (q.trim()) params.set('q', q.trim());
    if (maxPrice) params.set('maxPrice', maxPrice);
    try {
      setPhones(await api(`/api/public/used-phones?${params}`));
    } catch (e) {
      setPhones([]);
      say(e.message, false);
    }
  }, [q, maxPrice, say]);

  useEffect(() => {
    if (selling) return undefined; // the phone list is not shown while selling
    const t = setTimeout(loadCatalogue, 300);
    return () => clearTimeout(t);
  }, [loadCatalogue, selling]);

  function openEnquiry(phone) {
    setEnquiry({ phone, name: '', phoneNo: '', message: '' });
    // Wait for the form to render before moving to it.
    setTimeout(() => enquiryRef.current?.scrollIntoView(), 0);
  }

  async function submitEnquiry(ev) {
    ev.preventDefault();
    setSendingEnquiry(true);
    try {
      const res = await api(`/api/public/used-phones/${enquiry.phone.id}/enquiries`, send('POST', {
        name: enquiry.name, phone: enquiry.phoneNo, message: enquiry.message,
      }));
      say(res.message, true);
      setEnquiry(null);
      window.scrollTo(0, 0);
    } catch (e) {
      say(e.message, false);
      loadCatalogue(); // the phone may have just been sold
    } finally {
      setSendingEnquiry(false);
    }
  }

  const setSellField = field => ev => setSell(s => ({ ...s, [field]: ev.target.value }));

  async function submitSell(ev) {
    ev.preventDefault();
    if (!sell.name.trim() || !sell.phone.trim() || !sell.brand.trim() || !sell.model.trim() || sell.askingPrice === '') {
      say('Please fill in the fields marked in red.', false);
      return;
    }
    setSending(true);
    try {
      const r = await api('/api/public/sell-requests',
        send('POST', { ...sell, askingPrice: Number(sell.askingPrice) }));
      say('', true);
      setSellResult(r);
      setSell(EMPTY_SELL);
      setTimeout(() => resultRef.current?.scrollIntoView(), 0);
    } catch (e) {
      say(e.message, false);
    } finally {
      setSending(false);
    }
  }

  async function checkStatus(ev) {
    ev.preventDefault();
    try {
      const r = await api('/api/public/sell-requests/lookup',
        send('POST', { id: Number(lookup.id), phone: lookup.phone }));
      say('', true);
      setLookupResult(r);
    } catch (e) {
      setLookupResult(null);
      say(e.message, false);
    }
  }

  async function withdraw() {
    if (!lookup.id || !lookup.phone) {
      say('Enter your reference number and phone number first.', false);
      return;
    }
    if (!window.confirm('Withdraw this request?')) return;
    try {
      const r = await api('/api/public/sell-requests/cancel',
        send('POST', { id: Number(lookup.id), phone: lookup.phone }));
      say('Your request has been withdrawn.', true);
      setLookupResult(r);
    } catch (e) {
      say(e.message, false);
    }
  }

  return (
    <>
      <div className="view-switch" role="group" aria-label="Buy or sell">
        <button type="button" aria-pressed={!selling} onClick={() => show('buy')}>Buy a phone</button>
        <button type="button" aria-pressed={selling} onClick={() => show('sell')}>Sell your phone</button>
      </div>

      {!selling && (
      <>
      <section className="card" aria-label="Phones for sale">
        <h2>Second-hand phones for sale</h2>
        <p>Every phone is checked by our technicians. Send an enquiry and we will contact you to arrange a visit.</p>
        <div className="filters">
          <input type="search" value={q} onChange={ev => setQ(ev.target.value)}
            placeholder="Search brand or model" aria-label="Search phones" maxLength={80} />
          <input type="number" min="0" step="1" value={maxPrice} onChange={ev => setMaxPrice(ev.target.value)}
            placeholder="Max price" aria-label="Maximum price" />
        </div>
        <div className="phone-grid" aria-live="polite">
          {phones === null && 'Loading phones...'}
          {phones && phones.length === 0 && <p>No phones match right now. Check back soon.</p>}
          {phones && phones.map(p => <PhoneCard key={p.id} phone={p} onEnquire={() => openEnquiry(p)} />)}
        </div>
      </section>

      {enquiry && (
        <section className="card" aria-label="Enquire about a phone" ref={enquiryRef}>
          <h2>Enquire about {enquiry.phone.brand} {enquiry.phone.model}</h2>
          <form className="stack" onSubmit={submitEnquiry}>
            <label>Your name
              <input value={enquiry.name} onChange={ev => setEnquiry(e => ({ ...e, name: ev.target.value }))}
                required maxLength={100} autoComplete="name" autoFocus />
            </label>
            <label>WhatsApp / phone number
              <input type="tel" value={enquiry.phoneNo} onChange={ev => setEnquiry(e => ({ ...e, phoneNo: ev.target.value }))}
                required maxLength={30} autoComplete="tel" />
            </label>
            <label>Message (optional)
              <input value={enquiry.message} onChange={ev => setEnquiry(e => ({ ...e, message: ev.target.value }))}
                maxLength={500} placeholder="e.g. Can I see it on Saturday?" />
            </label>
            <div className="actions">
              <button type="submit" disabled={sendingEnquiry}>Send enquiry</button>
              <button type="button" className="secondary" onClick={() => setEnquiry(null)}>Close</button>
            </div>
          </form>
        </section>
      )}
      </>
      )}

      {selling && (
      <>
      <section className="card" aria-label="Sell your phone" id="sell">
        <h2>Sell your phone to us</h2>
        <p>
          Tell us about your phone and the price you want. We will review it and make an offer.
          Nothing is final until you bring the phone to the shop and agree.
        </p>
        <form className="stack" onSubmit={submitSell} noValidate>
          <div className="auto-grid">
            <label>Your name <input value={sell.name} onChange={setSellField('name')} required maxLength={100} autoComplete="name" /></label>
            <label>WhatsApp / phone number <input type="tel" value={sell.phone} onChange={setSellField('phone')} required maxLength={30} autoComplete="tel" /></label>
            <label>Brand <input value={sell.brand} onChange={setSellField('brand')} required maxLength={50} placeholder="e.g. Samsung" /></label>
            <label>Model <input value={sell.model} onChange={setSellField('model')} required maxLength={80} placeholder="e.g. Galaxy S21" /></label>
            <label>Storage <input value={sell.storage} onChange={setSellField('storage')} maxLength={20} placeholder="e.g. 128GB" /></label>
            <label>Condition
              <select value={sell.conditionGrade} onChange={setSellField('conditionGrade')}>
                <option value="LIKE_NEW">Like new</option>
                <option value="GOOD">Good</option>
                <option value="FAIR">Fair (visible wear)</option>
                <option value="POOR">Poor (cracks or faults)</option>
              </select>
            </label>
            <label>IMEI (optional) <input value={sell.imei} onChange={setSellField('imei')} maxLength={40} inputMode="numeric" /></label>
            <label>Your asking price <input type="number" min="1" step="0.01" value={sell.askingPrice} onChange={setSellField('askingPrice')} required /></label>
          </div>
          <label>Anything else we should know?
            <input value={sell.description} onChange={setSellField('description')} maxLength={1000}
              placeholder="e.g. battery replaced, comes with box" />
          </label>
          <div><button type="submit" disabled={sending}>Send for an offer</button></div>
        </form>
      </section>

      {sellResult && (
        <section className="card" aria-label="Request received" ref={resultRef}>
          <h2>Request received</h2>
          <RequestStatus r={sellResult} />
          <WhatsAppButton text={`Hi, I sent sell request #${sellResult.id} for my ${sellResult.brand} ${sellResult.model}`
            + ` (asking Rs ${price(sellResult.askingPrice)}).`}>
            Send photos on WhatsApp
          </WhatsAppButton>
        </section>
      )}

      <section className="card" aria-label="Check a sell request">
        <h2>Check on your request</h2>
        <form className="inline" onSubmit={checkStatus}>
          <label>Reference number
            <input type="number" min="1" value={lookup.id} onChange={ev => setLookup(l => ({ ...l, id: ev.target.value }))} required />
          </label>
          <label>Phone number used
            <input type="tel" value={lookup.phone} onChange={ev => setLookup(l => ({ ...l, phone: ev.target.value }))} required />
          </label>
          <button type="submit">Check status</button>
          <button type="button" className="secondary" onClick={withdraw}>Withdraw request</button>
        </form>
        <div aria-live="polite">{lookupResult && <RequestStatus r={lookupResult} />}</div>
      </section>
      </>
      )}
    </>
  );
}

function RequestStatus({ r }) {
  return (
    <>
      <p><strong>Reference number: {r.id}</strong> (keep this to check on your request)</p>
      <p>{r.brand} {r.model} - you asked Rs {price(r.askingPrice)}</p>
      {r.offerPrice != null && <p><strong>Our offer: Rs {price(r.offerPrice)}</strong></p>}
      <p>{STATUS_TEXT[r.status] || r.status}</p>
    </>
  );
}

function PhoneCard({ phone: p, onEnquire }) {
  const [shown, setShown] = useState(0);
  const ids = p.photoIds || [];
  const title = `${p.brand} ${p.model}`;
  return (
    <article className="phone">
      {ids.length === 0 ? (
        <div className="no-photo">No photo yet</div>
      ) : (
        <div className="gallery">
          <img className="main-photo" src={`/api/public/photos/${ids[shown]}`}
            alt={`${title}, photo ${shown + 1} of ${ids.length}`} loading="lazy" />
          {ids.length > 1 && (
            <div className="thumbs">
              {ids.map((id, i) => (
                <button key={id} type="button" className="thumb" onClick={() => setShown(i)}
                  aria-label={`Show photo ${i + 1} of ${ids.length}`} aria-pressed={i === shown}>
                  <img src={`/api/public/photos/${id}`} alt="" loading="lazy" />
                </button>
              ))}
            </div>
          )}
        </div>
      )}
      <div className="phone-head">
        <h3>{title}</h3>
        <span className={`badge grade-${(p.conditionGrade || '').toLowerCase()}`}>
          {GRADE_LABELS[p.conditionGrade] || p.conditionGrade}
        </span>
      </div>
      <p className="price">Rs {price(p.price)}</p>
      <ul className="spec-list">
        {p.storage && <li>{p.storage}</li>}
        {p.color && <li>{p.color}</li>}
        {p.batteryHealth != null && <li>Battery {p.batteryHealth}%</li>}
      </ul>
      {p.description && <p className="muted">{p.description}</p>}
      <div className="phone-actions">
        <button type="button" onClick={onEnquire}>I am interested</button>
        <WhatsAppButton text={`Hi, I am interested in the ${title}${p.storage ? ` (${p.storage})` : ''}`
          + ` listed for Rs ${price(p.price)} (ref #${p.id}). Is it still available?`}>
          WhatsApp
        </WhatsAppButton>
      </div>
    </article>
  );
}
