import { createContext, useCallback, useContext, useEffect, useMemo, useState } from 'react';
import { useNavigate } from 'react-router-dom';

const FlashContext = createContext(null);

// Success messages disappear by themselves; errors stay until dismissed or replaced.
const SUCCESS_MS = 4000;

/**
 * Shows status messages as a toast at the bottom of the screen (visible wherever the person has
 * scrolled to, which matters on a phone) and gives children two helpers:
 *   say(text, ok)  show a message
 *   guard(fn)      run an async action; shows its error, or sends staff to /login on a 401
 */
export function FlashProvider({ children, staff = false }) {
  // id changes on every message, so the same text twice still restarts the timer.
  const [flash, setFlash] = useState({ text: '', ok: true, id: 0 });
  const navigate = useNavigate();

  const say = useCallback((text, ok = true) => setFlash(f => ({ text, ok, id: f.id + 1 })), []);

  useEffect(() => {
    if (!flash.text || !flash.ok) return undefined;
    const t = setTimeout(() => setFlash(f => (f.id === flash.id ? { ...f, text: '' } : f)), SUCCESS_MS);
    return () => clearTimeout(t);
  }, [flash]);

  const guard = useCallback(async fn => {
    try {
      return await fn();
    } catch (e) {
      if (staff && e.status === 401) {
        navigate('/login');
      } else {
        say(e.message, false);
      }
      return undefined;
    }
  }, [navigate, say, staff]);

  const value = useMemo(() => ({ say, guard }), [say, guard]);
  const shown = !!flash.text;

  return (
    <FlashContext.Provider value={value}>
      {children}
      {/* Kept in the page even when empty so screen readers announce new messages.
          Tapping anywhere on it dismisses it (it can sit over a button at the bottom of a phone
          screen). Keyboard and screen-reader users have the close button. */}
      <div className={`toast${shown ? ' show' : ''}${shown && !flash.ok ? ' error' : ''}`}
        onClick={shown ? () => say('') : undefined}>
        <p id="msg" role="status" aria-live="polite" className={flash.ok ? 'ok' : 'err'}>{flash.text}</p>
        {shown && (
          <button type="button" className="toast-close" aria-label="Dismiss message" onClick={() => say('')}>
            ×
          </button>
        )}
      </div>
    </FlashContext.Provider>
  );
}

export const useFlash = () => useContext(FlashContext);
