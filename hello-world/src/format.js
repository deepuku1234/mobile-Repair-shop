/** Staff screens: always two decimals, e.g. 17000.00 */
export const money = n => Number(n || 0).toFixed(2);

/** Customer screens: friendly number, e.g. 17,000 */
export const price = n =>
  Number(n || 0).toLocaleString(undefined, { minimumFractionDigits: 0, maximumFractionDigits: 2 });

export const GRADE_LABELS = { LIKE_NEW: 'Like new', GOOD: 'Good', FAIR: 'Fair', POOR: 'Poor' };

/** "14:30:00" -> "14:30" */
export const hhmm = t => (t ? t.slice(0, 5) : '');

/** "2026-12-01" -> "Tuesday, 1 December 2026" */
export const longDate = d =>
  new Date(`${d}T00:00:00`).toLocaleDateString(undefined,
    { weekday: 'long', day: 'numeric', month: 'long', year: 'numeric' });

export const localDate = d => new Date(d).toLocaleDateString();
export const localDateTime = d => new Date(d).toLocaleString();

/** True when the signed-in user has one of the given roles. */
export const can = (me, ...roles) => !!me && roles.includes(me.role);
