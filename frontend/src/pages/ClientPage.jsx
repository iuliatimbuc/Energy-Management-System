import { useEffect, useState } from 'react';
import { getDevicesOfUser, getUser, getUserConsumption, getDeviceConsumption } from '../api';
import { useAuth } from '../auth';
import ConsumptionChart from '../components/ConsumptionChart';
import Notifications from '../components/Notifications.jsx';
import ChatBox from '../components/ChatBox';

// ziua de azi in format yyyy-mm-dd (ora locala)
const today = () => new Date().toLocaleDateString('sv-SE');

// Pagina CLIENT: device-urile lui + consumul pe ore pentru o zi aleasa din calendar.
export default function ClientPage() {
    const { session } = useAuth();
    const [profile, setProfile] = useState(null);
    const [devices, setDevices] = useState([]);
    const [error, setError] = useState('');
    const [loading, setLoading] = useState(true);

    // grafic
    const [date, setDate] = useState(today());
    const [deviceId, setDeviceId] = useState('');      // '' = toate device-urile
    const [hourly, setHourly] = useState([]);
    const [chartError, setChartError] = useState('');

    useEffect(() => {
        Promise.all([getUser(session.userId), getDevicesOfUser(session.userId)])
            .then(([p, d]) => {
                setProfile(p);
                setDevices(d);
            })
            .catch((e) => setError(e.message))
            .finally(() => setLoading(false));
    }, [session.userId]);

    // se reincarca graficul cand se schimba ziua sau device-ul
    useEffect(() => {
        setChartError('');
        const call = deviceId
            ? getDeviceConsumption(session.userId, deviceId, date)
            : getUserConsumption(session.userId, date);
        call.then(setHourly).catch((e) => setChartError(e.message));
    }, [session.userId, deviceId, date]);

    const totalMax = devices.reduce((sum, d) => sum + (d.maxConsumption || 0), 0);
    const dayTotal = hourly.reduce((sum, h) => sum + h.energy, 0);

    return (
        <div>
            <h1>Welcome{profile ? `, ${profile.firstName}` : ''}!</h1>
            {profile && (
                <p className="muted">
                    {profile.firstName} {profile.lastName} · {profile.email}
                </p>
            )}
            {error && <p className="error">{error}</p>}

            <div className="stats">
                <div className="stat">
                    <span className="stat-value">{devices.length}</span>
                    <span className="stat-label">My devices</span>
                </div>
                <div className="stat">
                    <span className="stat-value">{totalMax.toFixed(2)}</span>
                    <span className="stat-label">Total max consumption (kWh)</span>
                </div>
                <div className="stat">
                    <span className="stat-value">{dayTotal.toFixed(2)}</span>
                    <span className="stat-label">Consumed on {date} (kWh)</span>
                </div>
            </div>

            <section className="card chart-card">
                <div className="chart-header">
                    <h3>Energy consumption per hour</h3>
                    <div className="chart-controls">
                        <label>
                            Day
                            <input type="date" value={date} onChange={(e) => setDate(e.target.value)} />
                        </label>
                        <label>
                            Device
                            <select value={deviceId} onChange={(e) => setDeviceId(e.target.value)}>
                                <option value="">All my devices</option>
                                {devices.map((d) => (
                                    <option key={d.id} value={d.id}>
                                        {d.name}
                                    </option>
                                ))}
                            </select>
                        </label>
                    </div>
                </div>
                {chartError ? (
                    <p className="error">{chartError}</p>
                ) : dayTotal === 0 ? (
                    <p className="muted">No consumption recorded for this day.</p>
                ) : (
                    <ConsumptionChart data={hourly} />
                )}
            </section>

            <h3 className="section-title">My devices</h3>
            {loading ? (
                <p className="muted">Loading…</p>
            ) : devices.length === 0 ? (
                <div className="card">
                    <p className="muted">No devices are assigned to your account yet.</p>
                </div>
            ) : (
                <div className="device-grid">
                    {devices.map((d) => (
                        <div key={d.id} className="card device-card">
                            <h3>{d.name}</h3>
                            {d.description && <p className="muted">{d.description}</p>}
                            <dl>
                                <dt>Location</dt>
                                <dd>{d.location || '—'}</dd>
                                <dt>Max consumption</dt>
                                <dd>{d.maxConsumption} kWh</dd>
                            </dl>
                        </div>
                    ))}
                </div>
            )}
            <Notifications />
            <ChatBox />
        </div>
    );
}