import { useCallback, useEffect, useState } from 'react';
import { api, send } from '../api.js';
import { useFlash } from '../Flash.jsx';
import BulkPrices from './BulkPrices.jsx';

export default function RepairPrices() {
  const { say, guard } = useFlash();
  const [models, setModels] = useState([]);
  const [brand, setBrand] = useState('');
  const [modelId, setModelId] = useState('');
  const [items, setItems] = useState([]);
  const [drafts, setDrafts] = useState({});
  // Add a brand or models: brand (existing or new), one model per line, optional model to copy prices from.
  const [adding, setAdding] = useState({ brand: '', models: '', copyFrom: '' });
  const [addTried, setAddTried] = useState(false);

  const loadModels = useCallback(() => guard(async () => setModels(await api('/api/repair-prices/models'))), [guard]);
  useEffect(() => { loadModels(); }, [loadModels]);

  const brands = [...new Set(models.map(m => m.brand))];
  const modelsOfBrand = models.filter(m => m.brand === brand);

  function show(list) {
    setItems(list);
    setDrafts(Object.fromEntries(list.map(i => [i.issueId, i.price == null ? '' : String(i.price)])));
  }

  function pickBrand(value) {
    setBrand(value);
    setModelId('');
    show([]);
  }

  function pickModel(id) {
    setModelId(id);
    show([]);
    if (id) guard(async () => show(await api(`/api/repair-prices/models/${id}`)));
  }

  function savePrice(issueId) {
    guard(async () => {
      const list = await api(`/api/repair-prices/models/${modelId}/issues/${issueId}`,
        send('PUT', { price: Number(drafts[issueId]) }));
      show(list);
      say('Price saved.');
    });
  }

  // After a bulk save, show the new prices in the single-model editor above if a model is open there.
  function refreshOpenModel() {
    if (modelId) guard(async () => show(await api(`/api/repair-prices/models/${modelId}`)));
  }

  const typedModels = adding.models.split('\n').map(m => m.trim()).filter(Boolean);

  function addBrandModels(ev) {
    ev.preventDefault();
    setAddTried(true);
    if (!adding.brand.trim() || typedModels.length === 0) {
      say('Please fill in the fields marked in red.', false);
      return;
    }
    guard(async () => {
      const created = await api('/api/repair-prices/brands', send('POST', {
        brand: adding.brand.trim(),
        models: typedModels,
        copyFromModelId: adding.copyFrom ? Number(adding.copyFrom) : null,
      }));
      setAdding({ brand: '', models: '', copyFrom: '' });
      setAddTried(false);
      await loadModels();
      // Open the first new model so its prices can be checked or set straight away.
      const first = created[0];
      setBrand(first.brand);
      setModelId(String(first.id));
      show(await api(`/api/repair-prices/models/${first.id}`));
      const what = created.length === 1 ? `${first.brand} ${first.model}` : `${created.length} ${first.brand} models`;
      say(adding.copyFrom
        ? `${what} added with copied prices. Adjust them below if needed.`
        : `${what} added. Set its prices below so customers see an estimate.`);
    });
  }

  return (
    <>
      <section className="card" aria-label="Choose model">
        <h2>Repair prices</h2>
        <div className="grid">
          <label>Brand
            <select value={brand} onChange={ev => pickBrand(ev.target.value)}>
              <option value="">Select brand</option>
              {brands.map(b => <option key={b} value={b}>{b}</option>)}
            </select>
          </label>
          <label>Model
            <select value={modelId} onChange={ev => pickModel(ev.target.value)} disabled={!brand}>
              <option value="">Select model</option>
              {modelsOfBrand.map(m => <option key={m.id} value={m.id}>{m.model}</option>)}
            </select>
          </label>
        </div>
      </section>

      {modelId && (
        <section className="card" aria-label="Prices">
          <table>
            <thead><tr><th>Problem</th><th className="num">Price (Rs)</th><th>Actions</th></tr></thead>
            <tbody>
              {items.map(i => (
                <tr key={i.issueId}>
                  <td>{i.issue}</td>
                  <td className="num">
                    <input type="number" min="0.01" step="0.01" aria-label={`Price for ${i.issue}`}
                      value={drafts[i.issueId] ?? ''}
                      onChange={ev => setDrafts(d => ({ ...d, [i.issueId]: ev.target.value }))} />
                  </td>
                  <td>
                    <button className="small" onClick={() => savePrice(i.issueId)}
                      disabled={!drafts[i.issueId] || Number(drafts[i.issueId]) === Number(i.price)}>Save</button>
                  </td>
                </tr>
              ))}
              {items.length === 0 && <tr><td colSpan="3">Loading...</td></tr>}
            </tbody>
          </table>
        </section>
      )}

      <BulkPrices models={models} onChanged={refreshOpenModel} />

      <section className="card" aria-label="Add a brand or models">
        <h2>Add a brand or models</h2>
        <p className="muted">
          Pick an existing brand or type a new one, then list its models. A model without prices still shows
          to customers: they describe the problem and you quote after checking the phone.
        </p>
        <form className={`stack${addTried ? ' show-errors' : ''}`} onSubmit={addBrandModels} noValidate>
          <label>Brand
            <input value={adding.brand} list="known-brands" maxLength={50} required
              placeholder="e.g. Samsung, or a new brand such as Nothing" autoComplete="off"
              onChange={ev => setAdding(a => ({ ...a, brand: ev.target.value }))} />
            <datalist id="known-brands">
              {brands.map(b => <option key={b} value={b} />)}
            </datalist>
          </label>
          <label>Models (one per line)
            <textarea value={adding.models} rows={4} required
              placeholder={'e.g.\nGalaxy A56\nGalaxy S25'}
              onChange={ev => setAdding(a => ({ ...a, models: ev.target.value }))} />
            {typedModels.length > 1 && <span className="field-hint">{typedModels.length} models will be added</span>}
          </label>
          <label>Start with prices from
            <select value={adding.copyFrom} onChange={ev => setAdding(a => ({ ...a, copyFrom: ev.target.value }))}>
              <option value="">No prices yet (I&apos;ll set them)</option>
              {brands.map(b => (
                <optgroup key={b} label={b}>
                  {models.filter(m => m.brand === b).map(m => <option key={m.id} value={m.id}>{m.model}</option>)}
                </optgroup>
              ))}
            </select>
          </label>
          <div><button type="submit">Add</button></div>
        </form>
      </section>
    </>
  );
}
