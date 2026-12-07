import { useMemo, useState } from 'react';
import { ArrowRightIcon } from '../components/Icons.jsx';
import { searchModels } from './search.js';

// Phones shown at once. 60 divides evenly into 3 and 5 columns, so the last row of the grid is full.
const MAX_RESULTS = 60;

/**
 * Step 1: find the phone. Type part of its name ("a35", "iphone 14") and/or tap its brand, then tap the
 * phone. A phone that is not in the price list can be typed in by hand.
 *
 * models: null while loading, otherwise [{ id, brand, model }].
 * onPick receives { brand, model, modelId } (modelId is null for a phone typed in by hand).
 */
export default function DeviceStep({ models, onPick, initialBrand = '' }) {
  const [query, setQuery] = useState('');
  const [brand, setBrand] = useState(initialBrand);
  const [manual, setManual] = useState(false);
  const [hand, setHand] = useState({ brand: '', model: '' });
  const [tried, setTried] = useState(false);

  const brands = useMemo(() => [...new Set((models ?? []).map(m => m.brand))], [models]);
  const searching = query.trim() !== '' || brand !== '';
  const results = useMemo(
    () => (models && searching ? searchModels(models, query, brand) : []),
    [models, query, brand, searching],
  );

  // If the price list could not be loaded, the only way forward is typing the phone in.
  const showManual = manual || (models !== null && models.length === 0);

  function submitManual(ev) {
    ev.preventDefault();
    setTried(true);
    if (!hand.brand.trim() || !hand.model.trim()) return;
    onPick({ brand: hand.brand.trim(), model: hand.model.trim(), modelId: null });
  }

  if (showManual) {
    const brandBad = tried && !hand.brand.trim();
    const modelBad = tried && !hand.model.trim();
    return (
      <form className="stack" onSubmit={submitManual} noValidate>
        <label>Brand
          <input value={hand.brand} onChange={ev => setHand(h => ({ ...h, brand: ev.target.value }))}
            maxLength={50} placeholder="e.g. Nokia" autoComplete="off"
            aria-invalid={brandBad || undefined} aria-describedby={brandBad ? 'brand-err' : undefined} />
          {brandBad && <span className="field-error" id="brand-err" role="alert">Please enter the brand.</span>}
        </label>
        <label>Model
          <input value={hand.model} onChange={ev => setHand(h => ({ ...h, model: ev.target.value }))}
            maxLength={80} placeholder="e.g. G42" autoComplete="off"
            aria-invalid={modelBad || undefined} aria-describedby={modelBad ? 'model-err' : undefined} />
          {modelBad && <span className="field-error" id="model-err" role="alert">Please enter the model.</span>}
        </label>
        <div className="step-actions">
          <button type="submit" className="btn-lg">Continue <ArrowRightIcon /></button>
          {models !== null && models.length > 0 && (
            <button type="button" className="secondary" onClick={() => setManual(false)}>Search the list instead</button>
          )}
        </div>
      </form>
    );
  }

  return (
    <div className="stack">
      <label>Search your phone
        <input type="search" value={query} onChange={ev => setQuery(ev.target.value)}
          placeholder="Type a name, e.g. A35 or iPhone 14" autoComplete="off" enterKeyHint="search"
          disabled={models === null} />
      </label>

      <div>
        <p className="muted small-print" id="brand-label">Or pick the brand</p>
        <div className="chips" role="group" aria-labelledby="brand-label">
          {models === null && <span className="muted">Loading phones&hellip;</span>}
          {brands.map(b => (
            <button key={b} type="button" className="chip" aria-pressed={brand === b}
              onClick={() => setBrand(brand === b ? '' : b)}>{b}</button>
          ))}
        </div>
      </div>

      {searching && (
        <div aria-live="polite">
          {results.length > 0 ? (
            <>
              <ul className="model-list">
                {results.slice(0, MAX_RESULTS).map(m => (
                  <li key={m.id}>
                    <button type="button" className="model-row"
                      onClick={() => onPick({ brand: m.brand, model: m.model, modelId: m.id })}>
                      {/* The brand is only shown when it is not already picked above (a search across brands). */}
                      {!brand && <span className="model-brand">{m.brand}</span>}
                      <span className="model-name">{m.model}</span>
                    </button>
                  </li>
                ))}
              </ul>
              {results.length > MAX_RESULTS && (
                <p className="muted small-print">Showing {MAX_RESULTS} of {results.length}. Keep typing to narrow it down.</p>
              )}
            </>
          ) : (
            <p className="muted">No phone found for &ldquo;{query.trim() || brand}&rdquo;.</p>
          )}
        </div>
      )}

      {!searching && models !== null && (
        <p className="muted small-print">Start typing, or tap your phone&apos;s brand, to see your model.</p>
      )}

      <p className="unlisted">
        Can&apos;t find your phone?{' '}
        <button type="button" className="link-button" onClick={() => setManual(true)}>Enter it yourself</button>
      </p>
    </div>
  );
}
