import { useEffect, useState } from 'react';
import { api } from './api.js';

/** Used until the server answers, or if it cannot be reached. */
const FALLBACK = { name: 'Mobile Repair Shop', tagline: '', phone: null, phoneLink: null, whatsapp: null,
  defaultCountryCode: '91', address: null, mapUrl: null, open: null, close: null, days: [] };

// One request for the whole visit: every page and button shares the same answer.
let pending = null;
const load = () => {
  pending ??= api('/api/public/shop-info').catch(() => {
    pending = null; // try again on the next page
    return FALLBACK;
  });
  return pending;
};

/**
 * The shop's name, contact details and hours (set in application.properties, app.shop.*).
 * Returns FALLBACK first, then the real details once loaded.
 */
export function useShopInfo() {
  const [info, setInfo] = useState(FALLBACK);
  useEffect(() => {
    let alive = true;
    load().then(i => { if (alive) setInfo(i); });
    return () => { alive = false; };
  }, []);
  return info;
}

const DAY_ORDER = ['MONDAY', 'TUESDAY', 'WEDNESDAY', 'THURSDAY', 'FRIDAY', 'SATURDAY', 'SUNDAY'];
const title = d => d.charAt(0) + d.slice(1).toLowerCase();

/** "Monday to Saturday" for a run of days, otherwise "Monday, Wednesday, Friday". */
export function describeDays(days) {
  const sorted = DAY_ORDER.filter(d => days.includes(d));
  if (!sorted.length) return '';
  const run = sorted.every((d, i) => i === 0 || DAY_ORDER.indexOf(d) === DAY_ORDER.indexOf(sorted[i - 1]) + 1);
  if (run && sorted.length > 2) return `${title(sorted[0])} to ${title(sorted.at(-1))}`;
  return sorted.map(title).join(', ');
}

/** Whether the shop is open right now (by this phone's clock), from the opening hours. */
export function isOpenNow(info, now = new Date()) {
  if (!info.open || !info.close) return null;
  const today = DAY_ORDER[(now.getDay() + 6) % 7];
  if (!info.days.includes(today)) return false;
  const minutes = t => Number(t.slice(0, 2)) * 60 + Number(t.slice(3, 5));
  const current = now.getHours() * 60 + now.getMinutes();
  return current >= minutes(info.open) && current < minutes(info.close);
}
