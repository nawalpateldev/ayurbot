import React, { createContext, useCallback, useContext, useMemo, useState } from 'react';
import { apiRequest } from './api';
import type { PortalUser } from './types';

interface AuthContextValue {
  user: PortalUser | null;
  token: string | null;
  login: (email: string, password: string) => Promise<PortalUser>;
  logout: () => Promise<void>;
  clearSession: () => void;
}

const AuthContext = createContext<AuthContextValue | null>(null);

/**
 * Keeps the Sanctum Bearer token strictly in React memory (never localStorage/sessionStorage).
 */
export function AuthProvider({ children }: { children: React.ReactNode }) {
  const [user, setUser] = useState<PortalUser | null>(null);
  const [token, setToken] = useState<string | null>(null);

  const clearSession = useCallback(() => {
    setToken(null);
    setUser(null);
  }, []);

  const login = useCallback(async (email: string, password: string): Promise<PortalUser> => {
    const data = await apiRequest<{ token: string; user: PortalUser }>('/api/v1/auth/login', {
      method: 'POST',
      body: { email, password, device_name: 'ayurbot-web-portal' },
    });
    setToken(data.token);
    setUser(data.user);
    return data.user;
  }, []);

  const logout = useCallback(async () => {
    if (token) {
      try {
        await apiRequest('/api/v1/auth/logout', { method: 'POST', token });
      } catch {
        // Always clear client session even if token is already expired/revoked.
      }
    }
    clearSession();
  }, [token, clearSession]);

  const value = useMemo(
    () => ({ user, token, login, logout, clearSession }),
    [user, token, login, logout, clearSession]
  );

  return <AuthContext.Provider value={value}>{children}</AuthContext.Provider>;
}

export function useAuth(): AuthContextValue {
  const ctx = useContext(AuthContext);
  if (!ctx) throw new Error('useAuth must be used inside AuthProvider');
  return ctx;
}
