import React, {
  createContext,
  useCallback,
  useContext,
  useEffect,
  useMemo,
  useState,
} from 'react';
import {
  ApiClientError,
  apiService,
  getStoredToken,
  getStoredUser,
  setStoredToken,
  setStoredUser,
} from '../services/apiClient';
import { DEMO_USERS } from '../services/demoStore';
import {
  wsMessageClient,
  type WsConnectionState,
} from '../services/wsMessageClient';
import type {
  GlobalEnvironmentFilter,
  UserRole,
  UserSummaryDTO,
} from '../types/api';

export type BackendStatus = 'checking' | 'online' | 'offline';
export type DataMode = 'live' | 'demo';

const DEMO_ROLE_SESSION_KEY = 'vulnfollowup_demo_role';

function getStoredDemoRole(): UserRole | null {
  try {
    const val = window.sessionStorage.getItem(DEMO_ROLE_SESSION_KEY);
    if (val === 'ADMIN' || val === 'ANALYST' || val === 'VIEWER') {
      return val;
    }
    return null;
  } catch {
    return null;
  }
}

function setStoredDemoRole(role: UserRole | null): void {
  try {
    if (role) {
      window.sessionStorage.setItem(DEMO_ROLE_SESSION_KEY, role);
    } else {
      window.sessionStorage.removeItem(DEMO_ROLE_SESSION_KEY);
    }
  } catch {
    // Ignore storage errors
  }
}

interface AuthContextValue {
  user: UserSummaryDTO;
  activeRole: UserRole;
  isAuthenticatedLive: boolean;
  hasSession: boolean;
  dataMode: DataMode;
  backendStatus: BackendStatus;
  wsState: WsConnectionState;
  environmentFilter: GlobalEnvironmentFilter;
  setEnvironmentFilter: (env: GlobalEnvironmentFilter) => void;
  loginLive: (username: string, password: string) => Promise<UserSummaryDTO>;
  enterDemoMode: (role: UserRole) => void;
  switchDemoRole: (role: UserRole) => void;
  logout: () => void;
  refreshBackendHealth: () => Promise<BackendStatus>;
}

const AuthContext = createContext<AuthContextValue | null>(null);

export const AuthProvider: React.FC<{ children: React.ReactNode }> = ({
  children,
}) => {
  const initialToken = getStoredToken();
  const initialUser = getStoredUser();
  const initialDemoRole = getStoredDemoRole();

  const [token, setToken] = useState<string | null>(initialToken);
  const [liveUser, setLiveUser] = useState<UserSummaryDTO | null>(
    initialToken && initialUser ? initialUser : null
  );
  const [demoRole, setDemoRole] = useState<UserRole>(
    initialDemoRole ?? 'ADMIN'
  );
  const [demoActive, setDemoActive] = useState<boolean>(
    !(initialToken && initialUser) && initialDemoRole !== null
  );
  const [backendStatus, setBackendStatus] = useState<BackendStatus>('checking');
  const [wsState, setWsState] = useState<WsConnectionState>('disconnected');
  const [environmentFilter, setEnvironmentFilter] =
    useState<GlobalEnvironmentFilter>('ALL');

  const refreshBackendHealth = useCallback(async (): Promise<BackendStatus> => {
    setBackendStatus('checking');
    try {
      const health = await apiService.checkHealth();
      const nextStatus: BackendStatus =
        health.status === 'UP' ? 'online' : 'offline';
      setBackendStatus(nextStatus);
      return nextStatus;
    } catch {
      setBackendStatus('offline');
      return 'offline';
    }
  }, []);

  useEffect(() => {
    void refreshBackendHealth();
  }, [refreshBackendHealth]);

  useEffect(() => {
    return wsMessageClient.onStateChange(setWsState);
  }, []);

  useEffect(() => {
    if (token && liveUser) {
      wsMessageClient.connect(token);
    } else {
      wsMessageClient.disconnect();
    }
  }, [token, liveUser]);

  const loginLive = useCallback(
    async (username: string, password: string): Promise<UserSummaryDTO> => {
      try {
        const res = await apiService.login({ username, password });
        const resolvedUser: UserSummaryDTO = res.user ?? {
          id: res.userId ?? 0,
          username: res.username ?? username,
          email: `${username}@vulnfollowup.eu`,
          fullName: res.username ?? username,
          role: res.role ?? 'VIEWER',
        };
        setStoredDemoRole(null);
        setDemoActive(false);
        setStoredToken(res.accessToken);
        setStoredUser(resolvedUser);
        setToken(res.accessToken);
        setLiveUser(resolvedUser);
        setBackendStatus('online');
        return resolvedUser;
      } catch (err) {
        if (err instanceof ApiClientError && err.isNetworkError) {
          setBackendStatus('offline');
        }
        throw err;
      }
    },
    []
  );

  const enterDemoMode = useCallback((role: UserRole) => {
    wsMessageClient.disconnect();
    setStoredToken(null);
    setStoredUser(null);
    setToken(null);
    setLiveUser(null);
    setDemoRole(role);
    setDemoActive(true);
    setStoredDemoRole(role);
  }, []);

  const switchDemoRole = useCallback((role: UserRole) => {
    setDemoRole(role);
    setStoredDemoRole(role);
  }, []);

  const logout = useCallback(() => {
    wsMessageClient.disconnect();
    setStoredToken(null);
    setStoredUser(null);
    setStoredDemoRole(null);
    setToken(null);
    setLiveUser(null);
    setDemoActive(false);
  }, []);

  const isAuthenticatedLive = Boolean(token && liveUser);
  const hasSession = isAuthenticatedLive || demoActive;
  const dataMode: DataMode = isAuthenticatedLive ? 'live' : 'demo';
  const user: UserSummaryDTO = useMemo(
    () => (liveUser ? liveUser : DEMO_USERS[demoRole]),
    [liveUser, demoRole]
  );

  const value = useMemo<AuthContextValue>(
    () => ({
      user,
      activeRole: user.role,
      isAuthenticatedLive,
      hasSession,
      dataMode,
      backendStatus,
      wsState,
      environmentFilter,
      setEnvironmentFilter,
      loginLive,
      enterDemoMode,
      switchDemoRole,
      logout,
      refreshBackendHealth,
    }),
    [
      user,
      isAuthenticatedLive,
      hasSession,
      dataMode,
      backendStatus,
      wsState,
      environmentFilter,
      loginLive,
      enterDemoMode,
      switchDemoRole,
      logout,
      refreshBackendHealth,
    ]
  );

  return <AuthContext.Provider value={value}>{children}</AuthContext.Provider>;
};

export function useAuth(): AuthContextValue {
  const ctx = useContext(AuthContext);
  if (!ctx) {
    throw new Error('useAuth debe utilizarse dentro de <AuthProvider>');
  }
  return ctx;
}
