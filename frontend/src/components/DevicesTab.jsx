import { useEffect, useState } from 'react';
import {
  assignDevice,
  createDevice,
  deleteDevice,
  getDevices,
  getUsers,
  unassignDevice,
  updateDevice,
} from '../api';

const empty = { name: '', description: '', location: '', maxConsumption: '' };

export default function DevicesTab() {
  const [devices, setDevices] = useState([]);
  const [users, setUsers] = useState([]);
  const [form, setForm] = useState(empty);
  const [editId, setEditId] = useState(null);
  const [error, setError] = useState('');
  const [message, setMessage] = useState('');

  const load = () =>
    Promise.all([getDevices(), getUsers()])
      .then(([d, u]) => {
        setDevices(d);
        setUsers(u);
      })
      .catch((e) => setError(e.message));

  useEffect(() => {
    load();
  }, []);

  const change = (e) => setForm({ ...form, [e.target.name]: e.target.value });

  const reset = () => {
    setForm(empty);
    setEditId(null);
  };

  const submit = async (e) => {
    e.preventDefault();
    setError('');
    setMessage('');
    const body = { ...form, maxConsumption: Number(form.maxConsumption) };
    try {
      if (editId) {
        await updateDevice(editId, body);
        setMessage('Device updated');
      } else {
        await createDevice(body);
        setMessage('Device created');
      }
      reset();
      load();
    } catch (err) {
      setError(err.message);
    }
  };

  const edit = (d) => {
    setEditId(d.id);
    setForm({
      name: d.name,
      description: d.description || '',
      location: d.location || '',
      maxConsumption: d.maxConsumption,
    });
    setError('');
    setMessage('');
  };

  const remove = async (d) => {
    if (!window.confirm(`Delete device "${d.name}"?`)) return;
    setError('');
    try {
      await deleteDevice(d.id);
      setMessage('Device deleted');
      if (editId === d.id) reset();
      load();
    } catch (err) {
      setError(err.message);
    }
  };

  // asociere device -> user (sau eliberare)
  const changeOwner = async (d, value) => {
    setError('');
    setMessage('');
    try {
      if (value === '') await unassignDevice(d.id);
      else await assignDevice(d.id, value);
      setMessage(value === '' ? 'Device unassigned' : 'Device assigned');
      load();
    } catch (err) {
      setError(err.message);
    }
  };

  const ownerName = (userId) => {
    const u = users.find((x) => x.id === userId);
    return u ? u.username : `#${userId}`;
  };

  return (
    <div className="grid">
      <section className="card">
        <h3>{editId ? `Edit device #${editId}` : 'New device'}</h3>
        <form onSubmit={submit} className="form">
          <label>
            Name
            <input name="name" value={form.name} onChange={change} required maxLength={100} />
          </label>
          <label>
            Description
            <input name="description" value={form.description} onChange={change} maxLength={255} />
          </label>
          <label>
            Location
            <input name="location" value={form.location} onChange={change} maxLength={100} />
          </label>
          <label>
            Max consumption (kWh)
            <input
              name="maxConsumption"
              type="number"
              step="0.01"
              min="0.01"
              value={form.maxConsumption}
              onChange={change}
              required
            />
          </label>
          {error && <p className="error">{error}</p>}
          {message && <p className="success">{message}</p>}
          <div className="actions">
            <button className="btn" type="submit">
              {editId ? 'Save changes' : 'Create device'}
            </button>
            {editId && (
              <button className="btn secondary" type="button" onClick={reset}>
                Cancel
              </button>
            )}
          </div>
        </form>
      </section>

      <section className="card">
        <h3>Devices ({devices.length})</h3>
        <div className="table-wrap">
          <table>
            <thead>
              <tr>
                <th>ID</th>
                <th>Name</th>
                <th>Location</th>
                <th>Max (kWh)</th>
                <th>Assigned to</th>
                <th></th>
              </tr>
            </thead>
            <tbody>
              {devices.map((d) => (
                <tr key={d.id}>
                  <td>{d.id}</td>
                  <td>
                    <strong>{d.name}</strong>
                    {d.description && <div className="muted small">{d.description}</div>}
                  </td>
                  <td>{d.location}</td>
                  <td>{d.maxConsumption}</td>
                  <td>
                    <select
                      value={d.userId ?? ''}
                      onChange={(e) => changeOwner(d, e.target.value)}
                      title={d.userId ? `Owner: ${ownerName(d.userId)}` : 'Unassigned'}
                    >
                      <option value="">— unassigned —</option>
                      {users.map((u) => (
                        <option key={u.id} value={u.id}>
                          {u.username} ({u.firstName} {u.lastName})
                        </option>
                      ))}
                    </select>
                  </td>
                  <td>
                    <div className="actions">
                    <button className="btn small secondary" onClick={() => edit(d)}>
                      Edit
                    </button>
                    <button className="btn small danger" onClick={() => remove(d)}>
                      Delete
                    </button>
                  </div>
                  </td>
                </tr>
              ))}
              {devices.length === 0 && (
                <tr>
                  <td colSpan={6} className="muted">
                    No devices
                  </td>
                </tr>
              )}
            </tbody>
          </table>
        </div>
      </section>
    </div>
  );
}
