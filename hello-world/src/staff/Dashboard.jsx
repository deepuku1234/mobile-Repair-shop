import { useEffect, useState } from 'react';
import { api } from '../api.js';
import { useFlash } from '../Flash.jsx';
import { money } from '../format.js';

const Metric = ({ label, value }) => (
  <div className="metric"><div className="v">{value}</div><div className="l">{label}</div></div>
);

export default function Dashboard() {
  const { guard } = useFlash();
  const [d, setD] = useState(null);

  useEffect(() => { guard(async () => setD(await api('/api/dashboard'))); }, [guard]);

  if (!d) return <section className="card"><p>Loading...</p></section>;

  return (
    <section className="card" aria-label="Dashboard">
      <h2>Dashboard</h2>
      <div className="cards">
        <Metric label="Revenue today" value={money(d.revenueToday)} />
        <Metric label="Revenue this month" value={money(d.revenueMonth)} />
        <Metric label="Open jobs" value={d.openJobs} />
        <Metric label="Total jobs" value={d.totalJobs} />
        <Metric label="Outstanding balance" value={money(d.outstandingBalance)} />
      </div>
      <h3>Jobs by status</h3>
      <div className="stats">
        {Object.entries(d.jobsByStatus).map(([k, v]) => <span className="stat" key={k}>{k}: {v}</span>)}
      </div>
      <h3>Top device brands</h3>
      <div className="stats">
        {d.topBrands.length
          ? d.topBrands.map(b => <span className="stat" key={b.brand}>{b.brand}: {b.count}</span>)
          : 'No data yet.'}
      </div>
      <h3>Low stock</h3>
      {d.lowStock.length ? (
        <ul>
          {d.lowStock.map(p => (
            <li key={p.sku}>{p.name} ({p.sku}): {p.quantity} left, alert at {p.minQuantity}</li>
          ))}
        </ul>
      ) : 'All parts are above their low-stock level.'}
    </section>
  );
}
