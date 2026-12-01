/** Phone search for the booking page: "a35", "iphone14" and "note 14 pro" should all find their phone. */

/** Lower case with spaces and punctuation removed, so "Galaxy A35" and "galaxy-a35" compare equal. */
const compact = s => String(s).toLowerCase().replace(/[^a-z0-9+]/g, '');

/**
 * Models (optionally of one brand) that contain every word of the query. Each word is matched against
 * the brand and model together, in any order.
 */
export function searchModels(models, query, brand = '') {
  const words = String(query).toLowerCase().split(/\s+/).map(compact).filter(Boolean);
  return models.filter(m => (!brand || m.brand === brand)
    && words.every(w => compact(`${m.brand}${m.model}`).includes(w)));
}

const ICONS = [
  [/screen|display/, '\u{1F4F1}'],
  [/battery/, '\u{1F50B}'],
  [/charg/, '\u{1F50C}'],
  [/speaker|mic|audio|sound/, '\u{1F3A4}'],
  [/camera/, '\u{1F4F7}'],
  [/water|liquid|wet/, '\u{1F4A7}'],
  [/software|update|virus|slow|hang/, '\u{1F4BB}'],
  [/back|glass|body|frame/, '\u{1F6E1}\uFE0F'],
];

/** A friendly icon for a repair problem, picked from its name. */
export function issueIcon(name) {
  const text = String(name).toLowerCase();
  return ICONS.find(([re]) => re.test(text))?.[1] ?? '\u{1F527}';
}
