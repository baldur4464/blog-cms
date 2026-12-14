import { createContext, useContext, useEffect, useState, type ReactNode } from 'react';
import axios from 'axios';
import { authApi } from '../api/auth';
import { setAccessToken, API_ORIGIN } from '../api/client';
import i18n from '../i18n';

interface AuthUser {
  userId: string;
  username: string;
  role: string;
  preferredLocale: string | null;
  /** ADR-009 Patch: Passwortwechsel erzwungen (Claim "pwdChange"). */
  passwordChangeRequired: boolean;
}

interface AuthContextValue {
  user: AuthUser | null;
  isLoading: boolean;
  login: (username: string, password: string) => Promise<void>;
  logout: () => Promise<void>;
  /** Holt ein neues Access Token, z. B. nach einem Passwortwechsel. */
  refreshSession: () => Promise<void>;
}

const AuthContext = createContext<AuthContextValue | null>(null);

function decodeToken(token: string): AuthUser {
  const payload = JSON.parse(atob(token.split('.')[1].replace(/-/g, '+').replace(/_/g, '/')));
  const roles: string[] = payload.roles ?? [];
  const role = roles[0]?.replace('ROLE_', '') ?? 'AUTHOR';
  // ADR-014: sub = User-UUID, username als eigener Claim
  return {
    userId: payload.sub,
    username: payload.username,
    role,
    preferredLocale: payload.preferredLocale ?? null,
    passwordChangeRequired: payload.pwdChange === true,
  };
}

export function AuthProvider({ children }: { children: ReactNode }) {
  const [user, setUser] = useState<AuthUser | null>(null);
  const [isLoading, setIsLoading] = useState(true);

  useEffect(() => {
    // Try to restore session via refresh token cookie on page load
    axios
      .post<{ accessToken: string }>(`${API_ORIGIN}/api/auth/refresh`, {}, { withCredentials: true })
      .then((res) => {
        setAccessToken(res.data.accessToken);
        setUser(decodeToken(res.data.accessToken));
      })
      .catch(() => {
        setUser(null);
      })
      .finally(() => setIsLoading(false));
  }, []);

  useEffect(() => {
    const handleExpired = () => {
      setUser(null);
      setAccessToken(null);
    };
    window.addEventListener('auth:expired', handleExpired);
    return () => window.removeEventListener('auth:expired', handleExpired);
  }, []);

  // UI-Sprache aus dem Konto anwenden (ADR-018 Kapitel 3): preferredLocale gewinnt nach Login/Refresh.
  useEffect(() => {
    if (user?.preferredLocale && user.preferredLocale !== i18n.resolvedLanguage) {
      i18n.changeLanguage(user.preferredLocale);
    }
  }, [user?.preferredLocale]);

  const login = async (username: string, password: string) => {
    const res = await authApi.login({ username, password });
    setAccessToken(res.accessToken);
    setUser(decodeToken(res.accessToken));
  };

  const refreshSession = async () => {
    const res = await axios.post<{ accessToken: string }>(`${API_ORIGIN}/api/auth/refresh`, {}, { withCredentials: true });
    setAccessToken(res.data.accessToken);
    setUser(decodeToken(res.data.accessToken));
  };

  const logout = async () => {
    try {
      await authApi.logout();
    } finally {
      setAccessToken(null);
      setUser(null);
    }
  };

  return (
    <AuthContext.Provider value={{ user, isLoading, login, logout, refreshSession }}>
      {children}
    </AuthContext.Provider>
  );
}

export function useAuth(): AuthContextValue {
  const ctx = useContext(AuthContext);
  if (!ctx) throw new Error('useAuth must be used within AuthProvider');
  return ctx;
}
