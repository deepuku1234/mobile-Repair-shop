import { useState } from 'react';
import { ArrowRightIcon } from '../components/Icons.jsx';
import { price } from '../format.js';
import { issueIcon } from './search.js';

const OTHER = '__other__';

/** Screen or display repair: the shop's main repair, so it is shown first and highlighted. */
const isScreen = name => /screen|display/i.test(name);

/**
 * Step 2: what is wrong. Each problem is a big card with its price. "Something else" lets the customer
 * describe it; the shop then quotes after looking at the phone.
 *
 * issues: null while loading, otherwise [{ issueId, issue, price }].
 * selected: { name, price, custom } or null.
 */
export default function IssueStep({ device, issues, selected, onSelect, onNext, onBack }) {
  const [tried, setTried] = useState(false);
  // A phone typed in by hand has no price list, so it can only describe the problem.
  const listed = device.modelId !== null && (issues ?? []).length > 0;
  // Screen repairs first; the rest keep the order the price list gives them.
  const ordered = [...(issues ?? [])].sort((a, b) => Number(isScreen(b.issue)) - Number(isScreen(a.issue)));
  const choice = selected ? (selected.custom ? OTHER : selected.name) : '';
  const text = selected?.custom ? selected.name : '';

  function next() {
    setTried(true);
    if (!selected || !selected.name.trim()) return;
    onNext();
  }

  const missing = tried && (!selected || !selected.name.trim());

  return (
    <div className="stack">
      {issues === null && device.modelId !== null ? (
        <p className="muted" role="status">Loading the price list&hellip;</p>
      ) : (
        <fieldset className="choice-grid" aria-describedby={missing ? 'issue-err' : undefined}>
          <legend className="sr-only">What is wrong with the phone</legend>
          {listed && ordered.map(i => (
            <label key={i.issueId} className={`choice${isScreen(i.issue) ? ' featured' : ''}`}>
              <input type="radio" name="issue" value={i.issue} checked={choice === i.issue}
                onChange={() => onSelect({ name: i.issue, price: i.price, custom: false })} />
              <span className="choice-body">
                {isScreen(i.issue) && <span className="choice-badge">Most popular</span>}
                <span className="choice-icon" aria-hidden="true">{issueIcon(i.issue)}</span>
                <span className="choice-name">{i.issue}</span>
                {isScreen(i.issue) && (
                  <span className="choice-note">Cracked glass, lines, a black screen or touch not working</span>
                )}
                <span className="choice-price">Rs {price(i.price)}</span>
              </span>
            </label>
          ))}
          <label className="choice">
            <input type="radio" name="issue" value={OTHER} checked={choice === OTHER}
              onChange={() => onSelect({ name: text, price: null, custom: true })} />
            <span className="choice-body">
              <span className="choice-icon" aria-hidden="true">{'\u{1F527}'}</span>
              <span className="choice-name">{listed ? 'Something else' : 'Describe the problem'}</span>
              <span className="choice-price muted">We&apos;ll check and quote</span>
            </span>
          </label>
        </fieldset>
      )}

      {choice === OTHER && (
        <label>Tell us what is wrong
          <input value={text} onChange={ev => onSelect({ name: ev.target.value, price: null, custom: true })}
            maxLength={500} placeholder="e.g. Phone restarts by itself" autoFocus
            aria-invalid={missing || undefined} aria-describedby={missing ? 'issue-err' : undefined} />
        </label>
      )}

      {missing && (
        <p className="field-error" id="issue-err" role="alert">
          {choice === OTHER ? 'Please describe the problem.' : 'Please choose what is wrong.'}
        </p>
      )}

      {selected && !selected.custom && (
        <p className="estimate">
          Estimated price: <strong>Rs {price(selected.price)}</strong>
          <span className="muted"> The final price is confirmed after the phone is checked.</span>
        </p>
      )}

      <div className="step-actions">
        <button type="button" className="btn-lg" onClick={next}>Continue <ArrowRightIcon /></button>
        <button type="button" className="secondary" onClick={onBack}>Back</button>
      </div>
    </div>
  );
}
