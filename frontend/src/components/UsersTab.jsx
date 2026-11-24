import { useEffect, useState } from 'react';
import { createUser, deleteUser, getUsers, updateUser } from '../api';

const empty = { username: '', password: '', firstName: '', lastName: '', email: '', role: 'CLIENT' };

export default function UsersTab() {
  const [users, setUsers] = useState([]);
  const [form, setForm] = useState(empty);
  const [editId, setEditId] = useState(null);
  const [error, setError] = useState('');
  const [message, setMessage] = useState('');

  // aduce lista de user de la server
  const load = () =>
    getUsers()
      .then(setUsers)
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
    const body = { ...form };
    if (editId && !body.password) delete body.password; // parola goala = nu se schimba
    try {
      if (editId) {
        await updateUser(editId, body);
        setMessage('User updated');
      } else {
        await createUser(body);
        setMessage('User created');
      }
      reset();
      load();
    } catch (err) {
      setError(err.message);
    }
  };

  const edit = (u) => {
    setEditId(u.id);
    setForm({
      username: u.username,
      password: '',
      firstName: u.firstName,
      lastName: u.lastName,
      email: u.email,
      role: u.role,
    });
    setError('');
    setMessage('');
  };

  const remove = async (u) => {
    if (!window.confirm(`Delete user "${u.username}"? Their devices will be unassigned.`)) return;
    setError('');
    try {
      await deleteUser(u.id);
      setMessage('User deleted');
      if (editId === u.id) reset();
      load();
    } catch (err) {
      setError(err.message);
    }
  };

  return (
    <div className="grid">
      <section className="card">
        <h3>{editId ? `Edit user #${editId}` : 'New user'}</h3>
        <form onSubmit={submit} className="form">
          <label>
            Username
            <input name="username" value={form.username} onChange={change} required minLength={3} />
          </label>
          <label>
            Password
            <input
              name="password"
              type="password"
              value={form.password}
              onChange={change}
              required={!editId}
              minLength={4}
              placeholder={editId ? 'leave empty to keep current' : ''}
            />
          </label>
          <div className="row">
            <label>
              First name
              <input name="firstName" value={form.firstName} onChange={change} required />
            </label>
          </div>
            <div className="row">
                <label>
                    Last name
                    <input name="lastName" value={form.lastName} onChange={change} required />
                </label>
            </div>
          <label>
            Email
            <input name="email" type="email" value={form.email} onChange={change} required />
          </label>
          <label>
            Role
            <select name="role" value={form.role} onChange={change}>
              <option value="CLIENT">CLIENT</option>
              <option value="ADMIN">ADMIN</option>
            </select>
          </label>
          {error && <p className="error">{error}</p>}
          {message && <p className="success">{message}</p>}
          <div className="actions">
            <button className="btn" type="submit">
              {editId ? 'Save changes' : 'Create user'}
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
        <h3>Users ({users.length})</h3>
        <div className="table-wrap">
          <table>
            <thead>
              <tr>
                <th>ID</th>
                <th>Username</th>
                <th>Name</th>
                <th>Email</th>
                <th>Role</th>
                <th></th>
              </tr>
            </thead>
            <tbody>
              {users.map((u) => (
                <tr key={u.id}>
                  <td>{u.id}</td>
                  <td>{u.username}</td>
                  <td>
                    {u.firstName} {u.lastName}
                  </td>
                  <td>{u.email}</td>
                  <td>
                    <span className={`badge ${u.role.toLowerCase()}`}>{u.role}</span>
                  </td>
                  <td>
                    <div className="actions">
                    <button className="btn small secondary" onClick={() => edit(u)}>
                      Edit
                    </button>
                    <button className="btn small danger" onClick={() => remove(u)}>
                      Delete
                    </button>
                  </div>
                  </td>
                </tr>
              ))}
              {users.length === 0 && (
                <tr>
                  <td colSpan={6} className="muted">
                    No users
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
