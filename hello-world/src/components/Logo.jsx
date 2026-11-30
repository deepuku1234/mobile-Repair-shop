import { useId } from 'react';

/**
 * The shop's logo mark: a phone with a check mark, in the brand gradient. Replace this SVG with
 * your own logo file if you have one (keep the same size).
 */
export function LogoMark({ size = 34 }) {
  // Each logo on the page needs its own gradient id (header and footer both show one).
  const gradient = `logo-${useId().replace(/[^a-zA-Z0-9_-]/g, '')}`;
  return (
    <svg width={size} height={size} viewBox="0 0 40 40" aria-hidden="true" focusable="false" className="logo-mark">
      <defs>
        <linearGradient id={gradient} x1="0" y1="0" x2="1" y2="1">
          <stop offset="0" stopColor="#38bdf8" />
          <stop offset="1" stopColor="#2563eb" />
        </linearGradient>
      </defs>
      <rect width="40" height="40" rx="11" fill={`url(#${gradient})`} />
      <rect x="12.5" y="7" width="15" height="26" rx="3.5" fill="none" stroke="#fff" strokeWidth="2.4" />
      <path d="M17.2 20.4l2.3 2.3 4.4-4.6" fill="none" stroke="#fff" strokeWidth="2.4"
        strokeLinecap="round" strokeLinejoin="round" />
      <circle cx="20" cy="29.2" r="1.3" fill="#fff" />
    </svg>
  );
}

/** Logo mark plus the shop name. */
export default function Logo({ name, size }) {
  return (
    <span className="logo">
      <LogoMark size={size} />
      <span className="logo-name">{name}</span>
    </span>
  );
}
