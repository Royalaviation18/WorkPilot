import { createContext, useCallback, useContext, useEffect, useMemo, useState, type ReactNode } from 'react';
import { authApi } from '../api/auth';
import { readStoredSession, subscribeSessionEvents, writeStoredSession } from '../api/client';
import type { AuthResponse, LoginPayload, RegisterPayload, UserProfile } from '../types/api';

interface AuthContextValue {
  user: UserProfile | null;
  isBootstrapping: boolean;
  login: (payload: LoginPayload) => Promise<void>;
  register: (payload: RegisterPayload) => Promise<void>;
  logout: () => Promise<void>;
  updateUser: (profile: UserProfile) => void;
}

const AuthContext = createContext<AuthContextValue | null>(null);

export function AuthProvider({ children }: { children: ReactNode }) {
  const [user, setUser] = useState<UserProfile | null>(null);
  const [isBootstrapping, setIsBootstrapping] = useState<boolean>(() => readStoredSession() !== null);

  useEffect(() => {
    const unsubscribe = subscribeSessionEvents((auth: AuthResponse | null) => {
      if (auth) {
        setUser(auth.user);
      } else {
        setUser(null);
      }
    });

    const onStorage = (event: StorageEvent) => {
      if (event.key === 'workpilot.session.v1' && event.newValue === null) {
        setUser(null);
      }
    };
    window.addEventListener('storage', onStorage);

    const session = readStoredSession();
    if (!session) {
      setIsBootstrapping(false);
      return () => {
        unsubscribe();
        window.removeEventListener('storage', onStorage);
      };
    }

    const controller = new AbortController();
    authApi
      .getCurrentUser(controller.signal)
      .then((profile) => {
        setUser(profile);
      })
      .catch((error) => {
        if (error instanceof DOMException && error.name === 'AbortError') return;
        writeStoredSession(null);
        setUser(null);
      })
      .finally(() => {
        if (!controller.signal.aborted) {
          setIsBootstrapping(false);
        }
      });

    return () => {
      controller.abort();
      unsubscribe();
      window.removeEventListener('storage', onStorage);
    };
  }, []);

  const applyAuth = useCallback((auth: AuthResponse) => {
    writeStoredSession({ accessToken: auth.accessToken, refreshToken: auth.refreshToken });
    setUser(auth.user);
  }, []);

  const login = useCallback(
    async (payload: LoginPayload) => {
      const auth = await authApi.login(payload);
      applyAuth(auth);
    },
    [applyAuth]
  );

  const register = useCallback(
    async (payload: RegisterPayload) => {
      const auth = await authApi.register(payload);
      applyAuth(auth);
    },
    [applyAuth]
  );

  const logout = useCallback(async () => {
    const session = readStoredSession();
    writeStoredSession(null);
    setUser(null);
    if (session?.refreshToken) {
      try {
        await authApi.logout(session.refreshToken);
      } catch {
        // Session is already cleared locally; ignore network/revoked-token errors on sign-out
      }
    }
  }, []);

  const updateUser = useCallback((profile: UserProfile) => {
    setUser(profile);
  }, []);

  const value = useMemo<AuthContextValue>(
    () => ({ user, isBootstrapping, login, register, logout, updateUser }),
    [user, isBootstrapping, login, register, logout, updateUser]
  );

  return <AuthContext.Provider value={value}>{children}</AuthContext.Provider>;
}

export function useAuth(): AuthContextValue {
  const ctx = useContext(AuthContext);
  if (!ctx) {
    throw new Error('useAuth must be used within AuthProvider');
  }
  return ctx;
}
