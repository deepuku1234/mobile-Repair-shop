/** Date and time helpers for the booking page. All dates are "YYYY-MM-DD" strings in the shop's own calendar. */

const DAY_KEYS = ['SUNDAY', 'MONDAY', 'TUESDAY', 'WEDNESDAY', 'THURSDAY', 'FRIDAY', 'SATURDAY'];
const WEEKDAYS = ['Sun', 'Mon', 'Tue', 'Wed', 'Thu', 'Fri', 'Sat'];
const MONTHS = ['Jan', 'Feb', 'Mar', 'Apr', 'May', 'Jun', 'Jul', 'Aug', 'Sep', 'Oct', 'Nov', 'Dec'];

const pad = n => String(n).padStart(2, '0');

export const parseIso = iso => {
  const [y, m, d] = iso.split('-').map(Number);
  return new Date(y, m - 1, d);
};

export const toIso = d => `${d.getFullYear()}-${pad(d.getMonth() + 1)}-${pad(d.getDate())}`;

/** Every day the shop is open between the first and last bookable date (booking-info), in order. */
export function openDays(info) {
  if (!info?.minDate || !info?.maxDate) return [];
  const out = [];
  const end = parseIso(info.maxDate);
  for (let d = parseIso(info.minDate); d <= end; d = new Date(d.getFullYear(), d.getMonth(), d.getDate() + 1)) {
    if (info.days.includes(DAY_KEYS[d.getDay()])) out.push(toIso(d));
  }
  return out;
}

/** { top: "Today" | "Tomorrow" | "Wed", bottom: "2 Dec" } for a date chip. */
export function dayLabel(iso, todayIso) {
  const d = parseIso(iso);
  const today = parseIso(todayIso);
  const diff = Math.round((d - today) / 86_400_000);
  const top = diff === 0 ? 'Today' : diff === 1 ? 'Tomorrow' : WEEKDAYS[d.getDay()];
  return { top, bottom: `${d.getDate()} ${MONTHS[d.getMonth()]}` };
}

/** "Wed 2 Dec" */
export function shortDate(iso) {
  const d = parseIso(iso);
  return `${WEEKDAYS[d.getDay()]} ${d.getDate()} ${MONTHS[d.getMonth()]}`;
}

/** "09:30:00" -> "9:30 AM" */
export function time12(t) {
  const h = Number(t.slice(0, 2));
  const m = t.slice(3, 5);
  return `${h % 12 === 0 ? 12 : h % 12}:${m} ${h < 12 ? 'AM' : 'PM'}`;
}

/** Which part of the day a time such as "14:30:00" belongs to. */
export function partOfDay(t) {
  const h = Number(t.slice(0, 2));
  if (h < 12) return 'Morning';
  if (h < 16) return 'Afternoon';
  return 'Evening';
}
