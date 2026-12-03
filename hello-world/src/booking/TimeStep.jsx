import { useMemo, useState } from 'react';
import { ArrowRightIcon, ClockIcon } from '../components/Icons.jsx';
import { dayLabel, partOfDay, shortDate, time12 } from './dates.js';

const FIRST_DAYS = 14;
const PARTS = ['Morning', 'Afternoon', 'Evening'];

/**
 * Step 3: pick a day and a time. Days are chips for the days the shop is open (never a Sunday that would
 * be rejected), times are grouped into morning, afternoon and evening, and one tap takes the earliest
 * free time.
 *
 * days: the open days, "YYYY-MM-DD". slots: null while loading, otherwise [{ time, available }].
 * earliest: { date, time } | null | undefined (undefined while it is still being looked up).
 */
export default function TimeStep({ days, today, date, slots, slot, earliest, onDate, onSlot, onNext, onBack, pickup = false }) {
  // Wording follows the choice above: a pickup time, or the time the customer visits.
  const word = pickup ? 'pickup' : 'visit';
  const [showAll, setShowAll] = useState(false);
  const [tried, setTried] = useState(false);

  const visibleDays = showAll ? days : days.slice(0, FIRST_DAYS);
  const free = useMemo(() => (slots ?? []).filter(s => s.available), [slots]);
  // Only times that can still be booked are shown: times that have passed today would just be clutter.
  const groups = useMemo(() => PARTS
    .map(part => ({ part, times: free.filter(s => partOfDay(s.time) === part) }))
    .filter(g => g.times.length > 0), [free]);

  function next() {
    setTried(true);
    if (date && slot) onNext();
  }

  const missing = tried && (!date || !slot);

  return (
    <div className="stack">
      {earliest && (
        <div className="earliest">
          <ClockIcon aria-hidden="true" />
          <span className="earliest-text">
            <strong>Earliest {word}</strong>
            <span>{shortDate(earliest.date)}, {time12(earliest.time)}</span>
          </span>
          <button type="button" className="small" onClick={() => onDate(earliest.date, earliest.time)}>
            {date === earliest.date && slot === earliest.time ? 'Chosen' : 'Choose this'}
          </button>
        </div>
      )}

      <fieldset className="plain">
        <legend>{pickup ? 'Pickup day' : 'Visit day'}</legend>
        <div className="date-scroll">
          {visibleDays.map(d => {
            const label = dayLabel(d, today);
            return (
              <label key={d} className="date-chip">
                <input type="radio" name="day" value={d} checked={date === d} onChange={() => onDate(d)} />
                <span><span className="date-top">{label.top}</span><span className="date-bottom">{label.bottom}</span></span>
              </label>
            );
          })}
        </div>
        {!showAll && days.length > FIRST_DAYS && (
          <button type="button" className="link-button" onClick={() => setShowAll(true)}>More dates</button>
        )}
      </fieldset>

      <fieldset className="plain" aria-describedby={missing ? 'time-err' : undefined}>
        <legend>{pickup ? 'Pickup time' : 'Visit time'}</legend>
        <div aria-live="polite">
          {!date && <p className="muted">Choose a day to see the times.</p>}
          {date && slots === null && <p className="muted" role="status">Loading times&hellip;</p>}
          {date && slots !== null && free.length === 0 && (
            <p className="muted">No times are left on this day. Please choose another day.</p>
          )}
        </div>
        {groups.map(g => (
          <div key={g.part} className="slot-group">
            <h3>{g.part}</h3>
            <div className="slot-grid">
              {g.times.map(s => (
                <label key={s.time} className="slot">
                  <input type="radio" name="slot" value={s.time}
                    checked={slot === s.time} onChange={() => onSlot(s.time)} />
                  <span>{time12(s.time)}</span>
                </label>
              ))}
            </div>
          </div>
        ))}
      </fieldset>

      {missing && (
        <p className="field-error" id="time-err" role="alert">
          {date ? `Please choose a ${word} time.` : `Please choose a ${word} day and time.`}
        </p>
      )}

      <div className="step-actions">
        <button type="button" className="btn-lg" onClick={next}>Continue <ArrowRightIcon /></button>
        <button type="button" className="secondary" onClick={onBack}>Back</button>
      </div>
    </div>
  );
}
