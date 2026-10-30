import { Navigate } from 'react-router-dom';
import { useAuth } from '../auth';

// Restrictioneaza accesul la o pagina in functie de rol.
// Nelogat -> /login ; rol gresit -> pagina rolului sau.
export default function ProtectedRoute({ role, children }) {
  const { session } = useAuth();
  if (!session) return <Navigate to="/login" replace />;
  if (role && session.role !== role) return <Navigate to="/" replace />;
  return children;
}
