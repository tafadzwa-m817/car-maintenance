import { createContext, useContext, useEffect, useMemo, useState, type ReactNode } from 'react';
import { api, setToken, setRefreshToken, getToken, clearSession } from '../api/client';
import type { AuthResponse, Role } from '../types';

interface AuthUser {
  username: string;
  fullName: string;
  roles: Role[];
  mustChangePassword: boolean;
}

/** Returned by login when the password was right but a code is still needed. */
export interface MfaChallenge {
  mfaToken: string;
  username: string;
}

interface AuthState {
  user: AuthUser | null;
  loading: boolean;
  /** Resolves to a challenge when two-factor is on, or null once signed in. */
  login: (username: string, password: string) => Promise<MfaChallenge | null>;
  /** Completes a sign-in that was held for a second factor. */
  verifyMfa: (mfaToken: string, code: string) => Promise<void>;
  logout: () => Promise<void>;
  hasRole: (...roles: Role[]) => boolean;
  /** Called after a self-service password change clears the forced-change flag. */
  clearPasswordChangeRequirement: () => void;
}

const STORAGE_KEY = 'cms_user';
const AuthContext = createContext<AuthState | undefined>(undefined);

export function AuthProvider({ children }: { children: ReactNode }) {
  const [user, setUser] = useState<AuthUser | null>(() => {
    const raw = localStorage.getItem(STORAGE_KEY);
    return raw && getToken() ? (JSON.parse(raw) as AuthUser) : null;
  });
  const [loading, setLoading] = useState(false);

  useEffect(() => {
    if (user) {
      localStorage.setItem(STORAGE_KEY, JSON.stringify(user));
    } else {
      localStorage.removeItem(STORAGE_KEY);
    }
  }, [user]);

  /** Stores a completed session. Never called for an MFA challenge. */
  const acceptSession = (data: AuthResponse) => {
    setToken(data.token);
    setRefreshToken(data.refreshToken);
    setUser({
      username: data.username,
      fullName: data.fullName ?? data.username,
      roles: data.roles,
      mustChangePassword: data.mustChangePassword,
    });
  };

  const login = async (username: string, password: string) => {
    setLoading(true);
    try {
      const { data } = await api.post<AuthResponse>('/api/auth/login', { username, password });
      if (data.mfaRequired && data.mfaToken) {
        // No tokens are issued yet; the caller must collect a code.
        return { mfaToken: data.mfaToken, username: data.username };
      }
      acceptSession(data);
      return null;
    } finally {
      setLoading(false);
    }
  };

  const verifyMfa = async (mfaToken: string, code: string) => {
    setLoading(true);
    try {
      const { data } = await api.post<AuthResponse>('/api/auth/2fa/verify', { mfaToken, code });
      acceptSession(data);
    } finally {
      setLoading(false);
    }
  };

  const logout = async () => {
    const refreshToken = localStorage.getItem('cms_refresh_token');
    if (refreshToken) {
      // Best effort: the local session is cleared either way.
      await api.post('/api/auth/logout', { refreshToken }).catch(() => undefined);
    }
    clearSession();
    setUser(null);
  };

  const value = useMemo<AuthState>(
    () => ({
      user,
      loading,
      login,
      verifyMfa,
      logout,
      hasRole: (...roles: Role[]) => !!user && roles.some((r) => user.roles.includes(r)),
      clearPasswordChangeRequirement: () =>
        setUser((current) => (current ? { ...current, mustChangePassword: false } : current)),
    }),
    [user, loading],
  );

  return <AuthContext.Provider value={value}>{children}</AuthContext.Provider>;
}

export function useAuth(): AuthState {
  const ctx = useContext(AuthContext);
  if (!ctx) throw new Error('useAuth must be used within AuthProvider');
  return ctx;
}
