import { Link, useNavigate } from 'react-router-dom';
import { useAuth } from '../auth';

export default function Navbar() {
  const { session, signOut } = useAuth();
  const navigate = useNavigate();

  const logout = () => {
    signOut();
    navigate('/login');
  };

  return (
    <header className="navbar">
      <Link to="/" className="brand">
        ⚡ Energy Management System
      </Link>
      {session && (
        <div className="nav-right">
          <span className="who">
            {session.username} <span className={`badge ${session.role.toLowerCase()}`}>{session.role}</span>
          </span>
          <button className="btn secondary" onClick={logout}>
            Logout
          </button>
        </div>
      )}
    </header>
  );
}
