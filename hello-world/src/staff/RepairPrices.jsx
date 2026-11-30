import { useCallback, useEffect, useState } from 'react';
import { api, send } from '../api.js';
import { useFlash } from '../Flash.jsx';

export default function RepairPrices() {
  const { say, guard } = useFlash();
  const [models, setModels] = useState([]);
  const [brand, setBrand] = useState('');
  const [modelId, setModelId] = useState('');
  const [items, setItems] = useState([]);
  const [drafts, setDrafts] = useState({});
  const [newModel, setNewModel] = useState({ brand: '', model: '' });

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

  function addModel(ev) {
    ev.preventDefault();
    if (!modelId) {
      say('Choose an existing model above first. Its prices are copied to the new model.', false);
      return;
    }
    guard(async () => {
      const created = await api('/api/repair-prices/models',
        send('POST', { ...newModel, copyFromModelId: Number(modelId) }));
      setNewModel({ brand: '', model: '' });
      await loadModels();
      setBrand(created.brand);
      setModelId(String(created.id));
      show(await api(`/api/repair-prices/models/${created.id}`));
      say(`${created.brand} ${created.model} added. Update its prices below.`);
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

      <section className="card" aria-label="Add model">
        <h2>Add a new model</h2>
        <p>Prices are copied from the model chosen above, then you can adjust them.</p>
        <form className="grid" onSubmit={addModel}>
          <label>Brand <input value={newModel.brand} maxLength={50} required
            onChange={ev => setNewModel(n => ({ ...n, brand: ev.target.value }))} /></label>
          <label>Model <input value={newModel.model} maxLength={100} required
            onChange={ev => setNewModel(n => ({ ...n, model: ev.target.value }))} /></label>
          <div className="actions"><button type="submit">Add model</button></div>
        </form>
      </section>
    </>
  );
}
