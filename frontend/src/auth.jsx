import { createContext, useContext, useState } from 'react';
import { loadSession, saveSession } from './api';

// Tine minte userul logat (token, userId, username, role) in toata aplicatia.
const AuthContext = createContext(null);

export function AuthProvider({ children }) {
  const [session, setSession] = useState(loadSession());

  const signIn = (data) => {
    saveSession(data);
    setSession(data);
  };

  const signOut = () => {
    saveSession(null);
    setSession(null);
  };

  return (
    <AuthContext.Provider value={{ session, signIn, signOut }}>{children}</AuthContext.Provider>
  );
}

export const useAuth = () => useContext(AuthContext);
