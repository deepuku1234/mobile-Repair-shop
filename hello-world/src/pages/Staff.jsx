import { useEffect, useRef, useState } from 'react';
import { Navigate, useNavigate, useParams } from 'react-router-dom';
import { api } from '../api.js';
import { FlashProvider } from '../Flash.jsx';
import { can } from '../format.js';
import Jobs from '../staff/Jobs.jsx';
import Appointments from '../staff/Appointments.jsx';
import Customers from '../staff/Customers.jsx';
import Inventory from '../staff/Inventory.jsx';
import UsedPhones from '../staff/UsedPhones.jsx';
import Dashboard from '../staff/Dashboard.jsx';
import Users from '../staff/Users.jsx';
import RepairPrices from '../staff/RepairPrices.jsx';
import WhatsAppLog from '../staff/WhatsAppLog.jsx';
import Account from '../staff/Account.jsx';
import Logo from '../components/Logo.jsx';
import { useShopInfo } from '../shopInfo.js';

// roles: who may see the tab. No roles means everyone who is signed in.
const TABS = [
  { id: 'jobs', label: 'Repair jobs', View: Jobs },
  { id: 'appointments', label: 'Appointments', View: Appointments },
  { id: 'customers', label: 'Customers', View: Customers },
  { id: 'inventory', label: 'Inventory', View: Inventory },
  { id: 'usedphones', label: 'Used phones', View: UsedPhones },
  { id: 'dashboard', label: 'Dashboard', View: Dashboard, roles: ['ADMIN'] },
  { id: 'prices', label: 'Repair prices', View: RepairPrices, roles: ['ADMIN'] },
  { id: 'users', label: 'Users', View: Users, roles: ['ADMIN'] },
  { id: 'whatsapp', label: 'WhatsApp log', View: WhatsAppLog, roles: ['ADMIN'] },
  { id: 'account', label: 'My account', View: Account },
];

export default function Staff() {
  const { tab } = useParams();
  const navigate = useNavigate();
  const [me, setMe] = useState(null);
  const navRef = useRef(null);
  const shop = useShopInfo();

  useEffect(() => {
    api('/api/me').then(setMe).catch(() => navigate('/login'));
  }, [navigate]);

  // On a phone the tab bar scrolls sideways; keep the selected tab in view.
  useEffect(() => {
    navRef.current?.querySelector('[aria-selected="true"]')?.scrollIntoView({ block: 'nearest', inline: 'nearest' });
  }, [tab, me]);

  async function signOut() {
    try {
      await fetch('/api/logout', { method: 'POST' });
    } finally {
      navigate('/login');
    }
  }

  if (!me) return <main><p>Loading...</p></main>;

  const visible = TABS.filter(t => !t.roles || can(me, ...t.roles));
  const current = visible.find(t => t.id === tab);
  if (!current) return <Navigate to="/staff/jobs" replace />;
  const { View } = current;

  return (
    <>
      <header className="staff-header">
        <Logo name={shop.name} size={30} />
        <div className="who">
          <span>{me.username} ({me.role})</span>
          <button type="button" className="link" onClick={signOut}>Sign out</button>
        </div>
      </header>
      <nav role="tablist" aria-label="Sections" ref={navRef}>
        {visible.map(t => (
          <button key={t.id} role="tab" aria-selected={t.id === tab}
            onClick={() => navigate(`/staff/${t.id}`)}>{t.label}</button>
        ))}
      </nav>
      <main>
        {/* key resets the message and state when switching tabs */}
        <FlashProvider staff key={current.id}>
          <View me={me} />
        </FlashProvider>
      </main>
    </>
  );
}
