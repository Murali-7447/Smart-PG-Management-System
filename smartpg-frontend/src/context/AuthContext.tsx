import {
  createContext,
  useCallback,
  useContext,
  useEffect,
  useMemo,
  useState,
  type ReactNode,
} from 'react';
import {
  AUTH_TOKEN_STORAGE_KEY,
  AUTH_USER_STORAGE_KEY,
} from '../lib/httpClient';
import { authService } from '../services/authService';
import type {
  AuthResponse,
  LoginRequest,
  RegisterRequest,
  Role,
} from '../types/api';

interface AuthContextValue {
  user: AuthResponse | null;
  token: string | null;
  isAuthenticated: boolean;
  isInitializing: boolean;
  isStaff: boolean;
  isAdmin: boolean;
  isTenant: boolean;
  login: (credentials: LoginRequest) => Promise<AuthResponse>;
  register: (payload: RegisterRequest) => Promise<AuthResponse>;
  logout: () => void;
  hasRole: (allowedRoles: Role[]) => boolean;
}

const AuthContext = createContext<AuthContextValue | undefined>(undefined);

function readStoredUser(): AuthResponse | null {
  try {
    const raw = localStorage.getItem(AUTH_USER_STORAGE_KEY);
    return raw ? (JSON.parse(raw) as AuthResponse) : null;
  } catch {
    return null;
  }
}

export function AuthProvider({ children }: { children: ReactNode }) {
  const [token, setToken] = useState<string | null>(() =>
    localStorage.getItem(AUTH_TOKEN_STORAGE_KEY)
  );
  const [user, setUser] = useState<AuthResponse | null>(() => readStoredUser());
  const [isInitializing, setIsInitializing] = useState<boolean>(Boolean(token));

  const persistSession = useCallback((authData: AuthResponse) => {
    if (authData.token) {
      localStorage.setItem(AUTH_TOKEN_STORAGE_KEY, authData.token);
      setToken(authData.token);
    }
    localStorage.setItem(AUTH_USER_STORAGE_KEY, JSON.stringify(authData));
    setUser(authData);
  }, []);

  const logout = useCallback(() => {
    localStorage.removeItem(AUTH_TOKEN_STORAGE_KEY);
    localStorage.removeItem(AUTH_USER_STORAGE_KEY);
    setToken(null);
    setUser(null);
  }, []);

  useEffect(() => {
    if (!token) {
      setIsInitializing(false);
      return;
    }

    let isCancelled = false;
    authService
      .getCurrentUser()
      .then((currentUser) => {
        if (!isCancelled) {
          const mergedUser: AuthResponse = { ...currentUser, token };
          localStorage.setItem(
            AUTH_USER_STORAGE_KEY,
            JSON.stringify(mergedUser)
          );
          setUser(mergedUser);
        }
      })
      .catch(() => {
        if (!isCancelled) {
          logout();
        }
      })
      .finally(() => {
        if (!isCancelled) {
          setIsInitializing(false);
        }
      });

    return () => {
      isCancelled = true;
    };
  }, [token, logout]);

  const login = useCallback(
    async (credentials: LoginRequest): Promise<AuthResponse> => {
      const authData = await authService.login(credentials);
      persistSession(authData);
      return authData;
    },
    [persistSession]
  );

  const register = useCallback(
    async (payload: RegisterRequest): Promise<AuthResponse> => {
      const authData = await authService.register(payload);
      persistSession(authData);
      return authData;
    },
    [persistSession]
  );

  const hasRole = useCallback(
    (allowedRoles: Role[]) => {
      if (!user) return false;
      return allowedRoles.includes(user.role);
    },
    [user]
  );

  const value = useMemo<AuthContextValue>(
    () => ({
      user,
      token,
      isAuthenticated: Boolean(token && user),
      isInitializing,
      isStaff:
        user?.role === 'ROLE_ADMIN' || user?.role === 'ROLE_WARDEN',
      isAdmin: user?.role === 'ROLE_ADMIN',
      isTenant: user?.role === 'ROLE_TENANT',
      login,
      register,
      logout,
      hasRole,
    }),
    [user, token, isInitializing, login, register, logout, hasRole]
  );

  return <AuthContext.Provider value={value}>{children}</AuthContext.Provider>;
}

export function useAuth(): AuthContextValue {
  const context = useContext(AuthContext);
  if (!context) {
    throw new Error('useAuth must be used within an AuthProvider');
  }
  return context;
}
