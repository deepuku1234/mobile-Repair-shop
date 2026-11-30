import { useEffect, useRef } from 'react';

/** Brings an element into view; used when a panel opens away from what the person is looking at. */
export function scrollToTop(el) {
  el?.scrollIntoView({ behavior: 'smooth', block: 'start' });
}

/**
 * Returns a ref for a section that should scroll into view when it first appears (or when `key`
 * changes). On a phone the panel would otherwise open somewhere off-screen.
 */
export function useScrollIntoView(key) {
  const ref = useRef(null);
  useEffect(() => { scrollToTop(ref.current); }, [key]);
  return ref;
}
