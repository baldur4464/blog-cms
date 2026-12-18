import { createContext, useContext } from 'react';

// Context und Hook getrennt vom Provider (AuthContext.tsx), damit Fast Refresh funktioniert

export interface AuthUser {
  userId: string;
  username: string;
  role: string;
  preferredLocale: string | null;
  /** ADR-009 Patch: Passwortwechsel erzwungen (Claim "pwdChange"). */
  passwordChangeRequired: boolean;
}

export interface AuthContextValue {
  user: AuthUser | null;
  isLoading: boolean;
  login: (username: string, password: string) => Promise<void>;
  logout: () => Promise<void>;
  /** Übernimmt ein Access Token, z. B. nach der Einrichtung (ADR-026). */
  startSession: (accessToken: string) => void;
  /** Holt ein neues Access Token, z. B. nach einem Passwortwechsel. */
  refreshSession: () => Promise<void>;
}

export const AuthContext = createContext<AuthContextValue | null>(null);

export function useAuth(): AuthContextValue {
  const ctx = useContext(AuthContext);
  if (!ctx) throw new Error('useAuth must be used within AuthProvider');
  return ctx;
}
