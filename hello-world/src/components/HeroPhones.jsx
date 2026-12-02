/**
 * Home page picture: a phone with a cracked screen next to one with a brand-new display.
 * Drawn inline (no image download). Decorative, so it is hidden from screen readers.
 * To use a real photo instead, replace this with <img src="..." alt="" className="hero-art" />.
 */
export default function HeroPhones() {
  return (
    <svg className="hero-art" viewBox="0 0 320 190" aria-hidden="true" focusable="false"
      preserveAspectRatio="xMidYMid slice">
      <defs>
        <radialGradient id="hero-glow" cx="70%" cy="40%" r="70%">
          <stop offset="0" stopColor="#1e3a8a" stopOpacity=".55" />
          <stop offset="1" stopColor="#0a0a0b" stopOpacity="0" />
        </radialGradient>
        <linearGradient id="hero-new" x1="0" y1="0" x2="1" y2="1">
          <stop offset="0" stopColor="#0f172a" />
          <stop offset=".45" stopColor="#1d4ed8" />
          <stop offset="1" stopColor="#38bdf8" />
        </linearGradient>
        <linearGradient id="hero-wave" x1="0" y1="0" x2="1" y2="0">
          <stop offset="0" stopColor="#93c5fd" stopOpacity="0" />
          <stop offset=".5" stopColor="#e0f2fe" stopOpacity=".9" />
          <stop offset="1" stopColor="#93c5fd" stopOpacity="0" />
        </linearGradient>
      </defs>
      <rect width="320" height="190" fill="#0a0a0b" />
      <rect width="320" height="190" fill="url(#hero-glow)" />

      {/* Broken phone */}
      <g transform="rotate(-9 112 105)">
        <rect x="66" y="22" width="92" height="166" rx="14" fill="#27272a" stroke="#52525b" strokeWidth="1.5" />
        <rect x="72" y="30" width="80" height="150" rx="9" fill="#09090b" />
        <g fill="none" stroke="#e4e4e7" strokeWidth="1.1" strokeLinecap="round" opacity=".85">
          <path d="M118 92 L84 40 M118 92 L150 52 M118 92 L76 118 M118 92 L148 150 M118 92 L100 176 M118 92 L152 104" />
          <path d="M118 92 L132 34 M118 92 L74 74 M118 92 L126 178" opacity=".6" />
          <path d="M104 72 L113 82 L106 98 L118 108 L131 98 L128 80 Z" opacity=".7" />
          <path d="M92 60 L100 64 M140 70 L134 78 M90 132 L98 124 M136 136 L130 126" opacity=".55" />
        </g>
        <circle cx="118" cy="92" r="4" fill="#fafafa" opacity=".8" />
      </g>

      {/* New phone */}
      <g transform="rotate(6 210 100)">
        <rect x="162" y="10" width="96" height="174" rx="16" fill="#18181b" stroke="#3f3f46" strokeWidth="1.5" />
        <rect x="168" y="18" width="84" height="158" rx="11" fill="url(#hero-new)" />
        <path d="M168 120 C 190 96, 214 150, 252 100 L252 132 C 220 170, 196 116, 168 146 Z" fill="url(#hero-wave)" opacity=".6" />
        <rect x="198" y="23" width="24" height="6" rx="3" fill="#09090b" />
      </g>
    </svg>
  );
}
