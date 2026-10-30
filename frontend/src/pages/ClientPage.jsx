import { useEffect, useState } from 'react';
import { getDevicesOfUser, getUser } from '../api';
import { useAuth } from '../auth';

// Pagina CLIENT: vede doar device-urile asignate lui.
export default function ClientPage() {
  const { session } = useAuth();
  const [profile, setProfile] = useState(null);
  const [devices, setDevices] = useState([]);
  const [error, setError] = useState('');
  const [loading, setLoading] = useState(true);

  useEffect(() => {
    Promise.all([getUser(session.userId), getDevicesOfUser(session.userId)])
      .then(([p, d]) => {
        setProfile(p);
        setDevices(d);
      })
      .catch((e) => setError(e.message))
      .finally(() => setLoading(false));
  }, [session.userId]);

  const total = devices.reduce((sum, d) => sum + (d.maxConsumption || 0), 0);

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
          <span className="stat-value">{total.toFixed(2)}</span>
          <span className="stat-label">Total max consumption (kWh)</span>
        </div>
      </div>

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
    </div>
  );
}
