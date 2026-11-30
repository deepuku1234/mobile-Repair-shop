/**
 * Highlights missing or wrong fields in red, for every form in the app.
 *
 * Forms only need the usual HTML rules on their fields (required, min, maxlength, type="tel"...).
 * When someone tries to submit, the browser checks those rules and fires an "invalid" event for
 * each field that fails. This module then:
 *   - adds .show-errors to the form, so styles.css colours every failing field red;
 *   - shows the browser's own explanation under the field (data-error, e.g. "Please fill out this
 *     field."), so the problem is not shown by colour alone;
 *   - sets aria-invalid so screen readers announce the field as invalid.
 * Each field turns back to normal as soon as it is fixed. Nothing is red before the first try.
 *
 * Forms with noValidate (they show their own message) are checked here too, so they get the same
 * red highlights. Their own submit handler still runs and decides what to do.
 */

/** Where the message is shown: the field's <label>, or the <fieldset> of a radio group. */
const holderOf = el => (el.type === 'radio' ? el.closest('fieldset') : el.closest('label'));

function mark(el) {
  const holder = holderOf(el);
  // willValidate is false for disabled fields (e.g. "Device model" before a brand is chosen):
  // nobody can fill those in yet, so they are not shown as wrong.
  if (!el.willValidate || el.validity.valid) {
    el.removeAttribute('aria-invalid');
    holder?.removeAttribute('data-error');
  } else {
    el.setAttribute('aria-invalid', 'true');
    holder?.setAttribute('data-error', el.validationMessage);
  }
}

function clear(form) {
  form.classList.remove('show-errors');
  form.querySelectorAll('[aria-invalid]').forEach(el => el.removeAttribute('aria-invalid'));
  form.querySelectorAll('[data-error]').forEach(el => el.removeAttribute('data-error'));
}

export function startFormValidation() {
  // "invalid" does not bubble, so listen in the capture phase.
  document.addEventListener('invalid', ev => {
    const el = ev.target;
    if (!el.form) return;
    el.form.classList.add('show-errors');
    mark(el);
  }, true);

  // Re-check the whole form while it is being fixed. The whole form, not just the changed field:
  // a choice can add or unlock other fields (picking a brand unlocks "Device model"), and those
  // need their message too. Wait one tick so React has updated the page first.
  const recheck = ev => {
    const form = ev.target.form;
    if (!form || !form.classList.contains('show-errors')) return;
    setTimeout(() => form.querySelectorAll('input, select, textarea').forEach(mark), 0);
  };
  document.addEventListener('input', recheck, true);
  document.addEventListener('change', recheck, true);

  // Capture phase: this runs before the page's own React submit handler.
  document.addEventListener('submit', ev => {
    const form = ev.target;
    // checkValidity() fires "invalid" for each failing field, which marks them above.
    if (form.noValidate && !form.checkValidity()) {
      form.querySelector(':invalid')?.focus();
      return;
    }
    // A valid submission: forget earlier errors, so a form that is emptied after saving
    // does not suddenly show all its now-empty fields in red.
    clear(form);
  }, true);
}
