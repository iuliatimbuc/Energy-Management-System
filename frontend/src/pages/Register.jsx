import { useState } from 'react';
import { Link, Navigate, useNavigate } from 'react-router-dom';
import { register } from '../api';
import { useAuth } from '../auth';

const empty = { username: '', password: '', firstName: '', lastName: '', email: '' };

export default function Register() {
  const { session, signIn } = useAuth();
  const navigate = useNavigate();
  const [form, setForm] = useState(empty);
  const [error, setError] = useState('');
  const [loading, setLoading] = useState(false);

  if (session) return <Navigate to="/" replace />;

  const change = (e) => setForm({ ...form, [e.target.name]: e.target.value });

  const submit = async (e) => {
    e.preventDefault();
    setError('');
    setLoading(true);
    try {
      const data = await register(form); // conturile noi sunt mereu CLIENT
      signIn(data);
      navigate('/client');
    } catch (err) {
      setError(err.message);
    } finally {
      setLoading(false);
    }
  };

  return (
    <div className="card auth-card">
      <h2>Create account</h2>
      <form onSubmit={submit} className="form">
        <label>
          Username
          <input name="username" value={form.username} onChange={change} required minLength={3} />
        </label>
        <label>
          Password
          <input name="password" type="password" value={form.password} onChange={change} required minLength={4} />
        </label>
          <label>
            First name
            <input name="firstName" value={form.firstName} onChange={change} required />
          </label>
          <label>
            Last name
            <input name="lastName" value={form.lastName} onChange={change} required />
          </label>
        <label>
          Email
          <input name="email" type="email" value={form.email} onChange={change} required />
        </label>
        {error && <p className="error">{error}</p>}
        <button className="btn" type="submit" disabled={loading}>
          {loading ? 'Creating…' : 'Register'}
        </button>
      </form>
      <p className="muted">
        Already have an account? <Link to="/login">Login</Link>
      </p>
    </div>
  );
}
