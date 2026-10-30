import { useState } from 'react';
import UsersTab from '../components/UsersTab';
import DevicesTab from '../components/DevicesTab';

// Pagina ADMIN: CRUD pe useri, CRUD pe device-uri si asignarea device-urilor la useri.
export default function AdminPage() {
  const [tab, setTab] = useState('users');

  return (
    <div>
      <h1>Admin dashboard</h1>
      <div className="tabs">
        <button className={tab === 'users' ? 'tab active' : 'tab'} onClick={() => setTab('users')}>
          Users
        </button>
        <button className={tab === 'devices' ? 'tab active' : 'tab'} onClick={() => setTab('devices')}>
          Devices
        </button>
      </div>
      {tab === 'users' ? <UsersTab /> : <DevicesTab />}
    </div>
  );
}
