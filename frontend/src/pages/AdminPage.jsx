import { useState } from 'react';
import UsersTab from '../components/UsersTab';
import DevicesTab from '../components/DevicesTab';
import AdminChat from '../components/AdminChat';

// Pagina ADMIN: CRUD pe useri, CRUD pe device-uri, asignare si chat cu clientii.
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
                <button className={tab === 'chat' ? 'tab active' : 'tab'} onClick={() => setTab('chat')}>
                    Chat
                </button>
            </div>
            {tab === 'users' && <UsersTab />}
            {tab === 'devices' && <DevicesTab />}
            {tab === 'chat' && <AdminChat />}
        </div>
    );
}