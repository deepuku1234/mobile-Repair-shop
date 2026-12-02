import { useShopInfo } from '../shopInfo.js';

/**
 * The shop's logo mark: a red rounded square with the first letter of the shop's name
 * (app.shop.name). Replace this with your own logo file if you have one (keep the same size).
 */
export function LogoMark({ size = 34 }) {
  const { name } = useShopInfo();
  const letter = (name.trim().charAt(0) || 'M').toUpperCase();
  return (
    <svg width={size} height={size} viewBox="0 0 40 40" aria-hidden="true" focusable="false" className="logo-mark">
      <rect width="40" height="40" rx="9" fill="#dc2626" />
      <text x="20" y="28.5" textAnchor="middle" fontSize="24" fontWeight="800" fill="#fff"
        fontFamily="system-ui, -apple-system, 'Segoe UI', Roboto, sans-serif">{letter}</text>
    </svg>
  );
}

/** Logo mark, the shop name and a small "Phone service center" line under it. */
export default function Logo({ name, size, subtitle = 'Phone service center' }) {
  return (
    <span className="logo">
      <LogoMark size={size} />
      <span className="logo-text">
        <span className="logo-name">{name}</span>
        {subtitle && <span className="logo-sub">{subtitle}</span>}
      </span>
    </span>
  );
}
