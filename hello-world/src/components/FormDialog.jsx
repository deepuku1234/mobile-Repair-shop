import { useEffect, useId, useRef, useState } from 'react';
import { useNavigate } from 'react-router-dom';

/**
 * A pop-up form (replaces the browser's prompt boxes). On a phone it slides up from the bottom.
 *
 * Built on the native <dialog> element, so the browser handles focus, Esc to close, and keeps
 * keyboard and screen-reader users inside it while it is open.
 *
 * Put normal labelled inputs inside as children; give each a `name`. On submit, `onSubmit`
 * receives the values as a plain object. If it throws, the error is shown inside the dialog
 * (the page's message toast sits behind the dialog and could not be seen). If it succeeds,
 * `onClose` is called. Missing fields turn red as on every other form (formValidation.js).
 */
export default function FormDialog({ title, intro, submitLabel = 'Save', onSubmit, onClose, children }) {
  const ref = useRef(null);
  const titleId = useId();
  const navigate = useNavigate();
  const [error, setError] = useState('');
  const [busy, setBusy] = useState(false);

  useEffect(() => {
    const dialog = ref.current;
    dialog.showModal();
    // The browser focuses the first focusable thing (the × button). Start in the first field
    // instead, so staff can type straight away.
    dialog.querySelector('.dialog-panel :is(input:not([type=hidden]), select, textarea)')?.focus();
    return () => { if (dialog.open) dialog.close(); };
  }, []);

  async function submit(ev) {
    ev.preventDefault();
    setBusy(true);
    setError('');
    try {
      await onSubmit(Object.fromEntries(new FormData(ev.currentTarget)));
      onClose();
    } catch (e) {
      if (e.status === 401) navigate('/login');
      else setError(e.message);
    } finally {
      setBusy(false);
    }
  }

  return (
    <dialog ref={ref} className="dialog" aria-labelledby={titleId}
      // Esc: let React decide (it removes the dialog), rather than the browser closing it alone.
      onCancel={ev => { ev.preventDefault(); onClose(); }}
      // A tap on the dimmed background (outside the panel) closes it.
      onClick={ev => { if (ev.target === ref.current) onClose(); }}>
      <form className="dialog-panel stack" onSubmit={submit}>
        <div className="dialog-head">
          <h2 id={titleId}>{title}</h2>
          <button type="button" className="icon-button" aria-label="Close" onClick={onClose}>×</button>
        </div>
        {intro && <p className="muted">{intro}</p>}
        {children}
        {error && <p className="err" role="alert">{error}</p>}
        <div className="actions dialog-actions">
          <button type="button" className="secondary" onClick={onClose}>Cancel</button>
          <button type="submit" disabled={busy}>{busy ? 'Saving...' : submitLabel}</button>
        </div>
      </form>
    </dialog>
  );
}
