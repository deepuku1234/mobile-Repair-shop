import { useCallback, useEffect, useMemo, useState } from 'react';
import { api, send } from '../api.js';
import { useFlash } from '../Flash.jsx';

const ALL = '__all__';

/** One line telling what a bulk save did. */
function summary(r) {
  if (r.saved === 0) return `Nothing changed: all ${r.requested} prices were already set.`;
  return `${r.saved} price${r.saved === 1 ? '' : 's'} saved on ${r.models} model${r.models === 1 ? '' : 's'}`
    + (r.unchanged ? ` (${r.unchanged} already had that price).` : '.');
}

/**
 * Two ways to price many models without opening them one by one:
 *   1. the same prices for a whole brand (or every model);
 *   2. a table of all the brand's models side by side, where any number of different prices can be
 *      typed and saved together.
 * models: every active model [{ id, brand, model }]. onChanged: called after a save so the page can refresh.
 */
export default function BulkPrices({ models, onChanged }) {
  const { guard } = useFlash();
  const [issues, setIssues] = useState([]);

  useEffect(() => {
    guard(async () => setIssues(await api('/api/repair-prices/issues')));
  }, [guard]);

  if (models.length === 0 || issues.length === 0) return null;
  return (
    <>
      <SameForGroup models={models} issues={issues} onChanged={onChanged} />
      <BrandTable models={models} issues={issues} onChanged={onChanged} />
    </>
  );
}

/** Type a price for some repair problems and give it to every model of a brand, or to every model. */
function SameForGroup({ models, issues, onChanged }) {
  const { say, guard } = useFlash();
  const brands = [...new Set(models.map(m => m.brand))];
  const [target, setTarget] = useState('');
  const [values, setValues] = useState({});
  const [onlyMissing, setOnlyMissing] = useState(false);
  const [busy, setBusy] = useState(false);
  const [tried, setTried] = useState(false);

  const count = target === ALL ? models.length : models.filter(m => m.brand === target).length;
  // Only the problems that have a price typed are sent; blank ones are left as they are.
  const entries = issues
    .filter(i => String(values[i.id] ?? '').trim() !== '')
    .map(i => ({ issueId: i.id, price: Number(values[i.id]) }));

  async function apply(ev) {
    ev.preventDefault();
    setTried(true);
    if (!target) { say('Choose which models to update.', false); return; }
    if (entries.length === 0) { say('Type a price for at least one problem.', false); return; }
    if (entries.some(e => !(e.price > 0))) { say('Prices must be more than zero.', false); return; }
    const who = target === ALL ? `ALL ${count} models` : `all ${count} ${target} models`;
    const ask = onlyMissing
      ? `Fill in ${entries.length} missing price(s) for ${who}? Prices already set are kept.`
      : `Set ${entries.length} price(s) for ${who}? Their current prices for these problems will be replaced.`;
    if (!window.confirm(ask)) return;
    setBusy(true);
    await guard(async () => {
      const who2 = target === ALL ? { all: true } : { brand: target };
      const result = await api('/api/repair-prices/bulk', send('PUT', { ...who2, prices: entries, onlyMissing }));
      say(summary(result), true);
      onChanged();
    });
    setBusy(false);
  }

  return (
    <section className="card" aria-label="Same prices for many models">
      <h2>Same price for many models</h2>
      <p className="muted">
        Type a price for the problems you want, and it is given to every model of the brand you choose.
        Leave a problem blank to keep its prices as they are.
      </p>
      <form className={`stack${tried ? ' show-errors' : ''}`} onSubmit={apply} noValidate>
        <label>Which models
          <select value={target} required onChange={ev => setTarget(ev.target.value)}>
            <option value="">Choose&hellip;</option>
            <option value={ALL}>Every model ({models.length})</option>
            {brands.map(b => (
              <option key={b} value={b}>All {b} models ({models.filter(m => m.brand === b).length})</option>
            ))}
          </select>
        </label>
        <div className="auto-grid">
          {issues.map(i => (
            <label key={i.id}>{i.name} (Rs)
              <input type="number" inputMode="decimal" min="0.01" step="0.01" value={values[i.id] ?? ''}
                onChange={ev => setValues(v => ({ ...v, [i.id]: ev.target.value }))} placeholder="leave blank" />
            </label>
          ))}
        </div>
        <label className="check">
          <input type="checkbox" checked={onlyMissing} onChange={ev => setOnlyMissing(ev.target.checked)} />
          <span>Only fill in prices that are missing (do not change prices already set)</span>
        </label>
        <div>
          <button type="submit" disabled={busy}>
            {busy ? 'Saving…' : target ? `Apply to ${count} models` : 'Apply'}
          </button>
        </div>
      </form>
    </section>
  );
}

/** All of a brand's models in one table: type any prices, then save every change at once. */
function BrandTable({ models, issues, onChanged }) {
  const { say, guard } = useFlash();
  const brands = [...new Set(models.map(m => m.brand))];
  const [brand, setBrand] = useState('');
  const [original, setOriginal] = useState({}); // "modelId:issueId" -> price as saved
  const [draft, setDraft] = useState({});       // the same, as typed
  const [loading, setLoading] = useState(false);
  const [busy, setBusy] = useState(false);
  const rows = useMemo(() => models.filter(m => m.brand === brand), [models, brand]);

  const load = useCallback(async chosen => {
    if (!chosen) { setOriginal({}); setDraft({}); return; }
    setLoading(true);
    await guard(async () => {
      const cells = await api(`/api/repair-prices/cells?brand=${encodeURIComponent(chosen)}`);
      const map = Object.fromEntries(cells.map(c => [`${c.modelId}:${c.issueId}`, String(c.price)]));
      setOriginal(map);
      setDraft(map);
    });
    setLoading(false);
  }, [guard]);

  function pick(value) {
    setBrand(value);
    load(value);
  }

  const keyOf = (m, i) => `${m.id}:${i.id}`;
  const isChanged = (m, i) => {
    const typed = String(draft[keyOf(m, i)] ?? '').trim();
    if (typed === '') return false; // a cleared box keeps the saved price: prices cannot be removed here
    const saved = original[keyOf(m, i)];
    return saved === undefined || Number(typed) !== Number(saved);
  };
  const changes = useMemo(() => rows.flatMap(m => issues
    .filter(i => isChanged(m, i))
    .map(i => ({ modelId: m.id, issueId: i.id, price: Number(draft[keyOf(m, i)]) }))),
  [rows, issues, draft, original]);

  async function save() {
    if (changes.some(c => !(c.price > 0))) { say('Prices must be more than zero.', false); return; }
    setBusy(true);
    await guard(async () => {
      const result = await api('/api/repair-prices/bulk/rows', send('PUT', { rows: changes }));
      say(summary(result), true);
      await load(brand);
      onChanged();
    });
    setBusy(false);
  }

  return (
    <section className="card" aria-label="Edit a whole brand">
      <h2>Edit a whole brand</h2>
      <p className="muted">
        See every model of a brand with its prices, change as many as you like, then save them all together.
        Changed prices turn green.
      </p>
      <label>Brand
        <select value={brand} onChange={ev => pick(ev.target.value)}>
          <option value="">Select brand</option>
          {brands.map(b => <option key={b} value={b}>{b}</option>)}
        </select>
      </label>

      {brand && loading && <p className="muted" role="status">Loading prices&hellip;</p>}

      {brand && !loading && (
        <>
          <div className="price-grid-wrap">
            <table className="price-grid">
              <thead>
                <tr>
                  <th>Model</th>
                  {issues.map(i => <th key={i.id} className="num">{i.name}</th>)}
                </tr>
              </thead>
              <tbody>
                {rows.map(m => (
                  <tr key={m.id}>
                    <td><strong>{m.model}</strong></td>
                    {issues.map(i => (
                      <td key={i.id} className="num">
                        <input type="number" inputMode="decimal" min="0.01" step="0.01"
                          aria-label={`${m.model}: ${i.name} price`}
                          className={isChanged(m, i) ? 'cell-changed' : undefined}
                          value={draft[keyOf(m, i)] ?? ''}
                          onChange={ev => setDraft(d => ({ ...d, [keyOf(m, i)]: ev.target.value }))} />
                      </td>
                    ))}
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
          <div className="actions price-grid-actions">
            <button type="button" onClick={save} disabled={busy || changes.length === 0}>
              {busy ? 'Saving…' : changes.length === 0 ? 'No changes yet' : `Save ${changes.length} change${changes.length === 1 ? '' : 's'}`}
            </button>
            <button type="button" className="secondary" onClick={() => setDraft(original)}
              disabled={busy || changes.length === 0}>Undo changes</button>
          </div>
        </>
      )}
    </section>
  );
}
