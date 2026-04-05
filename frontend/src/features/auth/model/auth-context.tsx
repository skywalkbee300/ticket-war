import {
  useCallback,
  useEffect,
  useMemo,
  useState,
  type ReactNode,
} from "react";
import { loginApi, logoutApi, refreshApi } from "@/features/auth/api/auth-api";
import type { LoginRequest } from "@/features/auth/model/types";
import { AuthContext, type AuthContextValue } from "@/features/auth/model/auth-context-store";
import { getRoleFromAccessToken } from "@/shared/auth/jwt";
import {
  setAccessToken as setSessionAccessToken,
  setAuthFailureHandler,
  setRefreshHandler,
} from "@/shared/auth/session";

export function AuthProvider({ children }: { children: ReactNode }) {
  const [accessToken, setAccessToken] = useState<string | null>(null);
  const [isInitializing, setIsInitializing] = useState(true);

  const refreshSession = useCallback(async (): Promise<boolean> => {
    try {
      const response = await refreshApi();
      setAccessToken(response.accessToken);
      return true;
    } catch {
      setAccessToken(null);
      return false;
    }
  }, []);

  const login = useCallback(async (payload: LoginRequest): Promise<void> => {
    const response = await loginApi(payload);
    setAccessToken(response.accessToken);
  }, []);

  const logout = useCallback(async (): Promise<void> => {
    try {
      await logoutApi();
    } finally {
      setAccessToken(null);
    }
  }, []);

  useEffect(() => {
    setSessionAccessToken(accessToken);
  }, [accessToken]);

  useEffect(() => {
    setRefreshHandler(async () => {
      try {
        const response = await refreshApi();
        setAccessToken(response.accessToken);
        return response.accessToken;
      } catch {
        setAccessToken(null);
        return null;
      }
    });

    setAuthFailureHandler(() => {
      setAccessToken(null);
    });

    return () => {
      setRefreshHandler(null);
      setAuthFailureHandler(null);
    };
  }, []);

  useEffect(() => {
    let mounted = true;

    void (async () => {
      try {
        await refreshSession();
      } finally {
        if (mounted) {
          setIsInitializing(false);
        }
      }
    })();

    return () => {
      mounted = false;
    };
  }, [refreshSession]);

  const value = useMemo<AuthContextValue>(
    () => ({
      accessToken,
      role: getRoleFromAccessToken(accessToken),
      isAuthenticated: Boolean(accessToken),
      isInitializing,
      login,
      logout,
      refreshSession,
    }),
    [accessToken, isInitializing, login, logout, refreshSession]
  );

  return <AuthContext.Provider value={value}>{children}</AuthContext.Provider>;
}
