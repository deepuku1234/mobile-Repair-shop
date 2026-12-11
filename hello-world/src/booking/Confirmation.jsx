import { useEffect, useRef, useState } from 'react';
import { CheckIcon, ClockIcon, MapPinIcon, PhoneIcon } from '../components/Icons.jsx';
import { telHref, WhatsAppButton } from '../components/Public.jsx';
import { longDate, price } from '../format.js';
import { buildIcs, downloadIcs } from './calendar.js';
import { time12 } from './dates.js';

/** Where "Get directions" opens: the shop's own map link, otherwise a map search for its address. */
const mapsHref = shop => shop.mapUrl
  || (shop.address ? `https://www.google.com/maps/search/?api=1&query=${encodeURIComponent(shop.address)}` : null);

/**
 * Shown after a booking: a big copyable booking number, one-tap "add to calendar", share on WhatsApp,
 * directions, and what to bring.
 */
export default function Confirmation({ booked, shop, info, onAnother }) {
  const [copied, setCopied] = useState(false);
  const headingRef = useRef(null);
  useEffect(() => { headingRef.current?.focus({ preventScroll: true }); }, []);

  const when = `${longDate(booked.appointmentDate)} at ${time12(booked.slotTime)}`;
  const device = `${booked.deviceBrand} ${booked.deviceModel}`;
  const pickup = booked.serviceType === 'PICKUP';
  // What the customer typed. It can be empty: with a saved location the address is optional.
  const typedPlace = pickup
    ? [booked.pickupAddress, booked.pickupLandmark && `near ${booked.pickupLandmark}`, booked.pickupPincode]
      .filter(Boolean).join(', ')
    : '';
  const pickupPlace = typedPlace || (pickup ? 'the location you shared' : '');
  // Directions only help when the customer is coming to the shop.
  const directions = pickup ? null : mapsHref(shop);

  async function copyNumber() {
    try {
      await navigator.clipboard.writeText(String(booked.id));
      setCopied(true);
      setTimeout(() => setCopied(false), 2500);
    } catch {
      // Some browsers block the clipboard: select the number so it can be copied by hand.
      const range = document.createRange();
      range.selectNodeContents(document.getElementById('booking-number'));
      const selection = window.getSelection();
      selection.removeAllRanges();
      selection.addRange(range);
    }
  }

  function addToCalendar() {
    downloadIcs(`repair-appointment-${booked.id}.ics`, buildIcs({
      id: booked.id,
      shopName: shop.name,
      address: pickup ? (typedPlace || 'Shared location pin') : shop.address,
      date: booked.appointmentDate,
      time: booked.slotTime,
      minutes: info?.slotMinutes,
      summary: pickup ? `Phone pickup by ${shop.name}` : `Phone repair at ${shop.name}`,
      description: `Booking number ${booked.id}. ${device}: ${booked.issue}.`
        + (shop.phone ? ` Questions? Call ${shop.phone}.` : ''),
    }));
  }

  const shareText = pickup
    ? `Phone pickup booked with ${shop.name}: ${when}. ${device}, ${booked.issue}. Booking number ${booked.id}.`
      + ` Pickup from: ${typedPlace || 'my shared location'}`
    : `Phone repair booked at ${shop.name}: ${when}. ${device}, ${booked.issue}. Booking number ${booked.id}.`
      + (shop.address ? ` Address: ${shop.address}` : '');

  return (
    <section className="card confirm-card" aria-label="Booking confirmation">
      <span className="confirm-tick"><CheckIcon width={30} height={30} /></span>
      <h2 tabIndex={-1} ref={headingRef}>
        {pickup ? 'Pickup booked' : 'You\u2019re booked'}, {booked.customerName.split(' ')[0]}!
      </h2>
      <p className="confirm-when"><ClockIcon width={18} height={18} aria-hidden="true" /> {when}</p>

      <div className="confirm-number-box">
        <span className="muted">Your booking number</span>
        <strong id="booking-number" className="confirm-code">{booked.id}</strong>
        <button type="button" className="secondary small" onClick={copyNumber} aria-live="polite">
          {copied ? 'Copied' : 'Copy number'}
        </button>
      </div>
      <p className="muted">Keep it safe: you&apos;ll need it to cancel.</p>
      {info?.whatsappNotifications && <p>A confirmation is on its way to your WhatsApp.</p>}

      <div className="confirm-details">
        <p>{device}<br /><span className="muted">{booked.issue}</span></p>
        {booked.estimatedPrice != null && (
          <p>Estimated price: <strong>Rs {price(booked.estimatedPrice)}</strong><br />
            <span className="muted">The final price is confirmed after the phone is checked.</span></p>
        )}
        {pickup ? (
          <p><MapPinIcon width={16} height={16} aria-hidden="true" />
            <span>Our pickup partner will collect it from:<br /><strong>{pickupPlace}</strong>
              {booked.pickupLat != null && <><br /><span className="muted">Your exact location is saved for the pickup.</span></>}
            </span></p>
        ) : (
          shop.address && <p><MapPinIcon width={16} height={16} aria-hidden="true" /> {shop.address}</p>
        )}
      </div>

      <div className="confirm-actions">
        <button type="button" onClick={addToCalendar}>Add to calendar</button>
        {/* No number in the link: WhatsApp then lets the person choose who to send it to. */}
        <a className="btn btn-whatsapp" href={`https://wa.me/?text=${encodeURIComponent(shareText)}`}
          target="_blank" rel="noopener noreferrer">Share on WhatsApp</a>
        {directions && (
          <a className="btn btn-outline" href={directions} target="_blank" rel="noopener noreferrer">
            <MapPinIcon aria-hidden="true" /> Get directions
          </a>
        )}
        {shop.phone && (
          <a className="btn btn-outline" href={telHref(shop)}><PhoneIcon aria-hidden="true" /> Call the shop</a>
        )}
        <WhatsAppButton text={pickup
          ? `Hi, I have booked a phone pickup #${booked.id} for ${when} (${device}: ${booked.issue}).`
          : `Hi, I have booked repair appointment #${booked.id} for ${when} (${device}: ${booked.issue}).`}>
          Message the shop
        </WhatsAppButton>
      </div>

      <div className="bring">
        {pickup ? (
          <>
            <h3>Before the pickup</h3>
            <ul>
              <li>Keep the phone ready, with its charger if the charging is the problem.</li>
              <li>Take out your SIM and memory card.</li>
              <li>If you can, back up your photos first. Some repairs need the phone to be reset.</li>
              <li>Keep this booking number ({booked.id}) handy for the pickup partner.</li>
            </ul>
          </>
        ) : (
          <>
            <h3>What to bring</h3>
            <ul>
              <li>Your phone, and its charger if the charging is the problem.</li>
              <li>This booking number ({booked.id}).</li>
              <li>If you can, back up your photos first. Some repairs need the phone to be reset.</li>
            </ul>
          </>
        )}
      </div>

      <button type="button" className="secondary" onClick={onAnother}>Book another appointment</button>
    </section>
  );
}
