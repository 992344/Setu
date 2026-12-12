import React, { createContext, useCallback, useContext, useEffect, useMemo, useState } from 'react';
import { api, initApi, setToken, setUnauthorizedHandler, User } from './api';
import { removeItem } from './storage';

type AuthState = {
  ready: boolean;
  user: User | null;
  activate: (mobile: string, code: string, pin: string) => Promise<void>;
  login: (mobile: string, pin: string) => Promise<void>;
  logout: () => Promise<void>;
  refresh: () => Promise<void>;
};

const Ctx = createContext<AuthState | null>(null);

export function AuthProvider({ children }: { children: React.ReactNode }) {
  const [ready, setReady] = useState(false);
  const [user, setUser] = useState<User | null>(null);

  const logout = useCallback(async () => {
    await setToken(null);
    await removeItem('setu.chat');
    setUser(null);
  }, []);

  useEffect(() => {
    setUnauthorizedHandler(() => {
      logout();
    });
    (async () => {
      const { hasToken } = await initApi();
      if (hasToken) {
        try {
          setUser(await api.me());
        } catch {
          // offline or expired: keep the login screen
        }
      }
      setReady(true);
    })();
  }, [logout]);

  const value = useMemo<AuthState>(
    () => ({
      ready,
      user,
      activate: async (mobile, code, pin) => {
        const r = await api.activate(mobile, code, pin);
        await setToken(r.token);
        setUser(r.user);
      },
      login: async (mobile, pin) => {
        const r = await api.login(mobile, pin);
        await setToken(r.token);
        setUser(r.user);
      },
      logout,
      refresh: async () => setUser(await api.me()),
    }),
    [ready, user, logout],
  );

  return <Ctx.Provider value={value}>{children}</Ctx.Provider>;
}

export function useAuth() {
  const c = useContext(Ctx);
  if (!c) throw new Error('useAuth outside AuthProvider');
  return c;
}
