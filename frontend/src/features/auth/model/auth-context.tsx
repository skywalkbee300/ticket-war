import {
  useCallback,
  useEffect,
  useMemo,
  useRef,
  useState,
  type ReactNode,
} from "react";
import { loginApi, logoutApi, refreshApi } from "@/features/auth/api/auth-api";
import type { LoginRequest } from "@/features/auth/model/types";
import { AuthContext, type AuthContextValue } from "@/features/auth/model/auth-context-store";
import { publishAuthChange, subscribeAuthChanges } from "./auth-events";
import { clearUserBookingState, synchronizeBookingOwner } from "./clear-booking-state";
import { ApiError } from "@/shared/api/errors";
import { getRoleFromAccessToken } from "@/shared/auth/jwt";
import {
  setAccessToken as setSessionAccessToken,
  setAuthFailureHandler,
  setRefreshHandler,
} from "@/shared/auth/session";

export function AuthProvider({ children }: { children: ReactNode }) {
  const [accessToken, setAccessToken] = useState<string | null>(null);
  const [isInitializing, setIsInitializing] = useState(true);
  const generation = useRef(0);
  const token = useRef<string | null>(null);
  const refreshFailure = useRef<unknown>(null);
  const pendingRefresh = useRef<{ generation: number; promise: Promise<boolean> } | null>(null);
  const invalidatePending = useCallback(() => { ++generation.current; }, []);

  const commitToken = useCallback((value: string | null) => {
    if (value) synchronizeBookingOwner(value);
    token.current = value;
    setSessionAccessToken(value);
    setAccessToken(value);
  }, []);

  const refreshSession = useCallback((): Promise<boolean> => {
    const current = generation.current;
    if (pendingRefresh.current?.generation === current) return pendingRefresh.current.promise;
    const promise = (async () => {
      refreshFailure.current = null;
      try {
        const response = await refreshApi();
        if (generation.current !== current) return false;
        commitToken(response.accessToken);
        return true;
      } catch (error) {
        if (generation.current === current) {
          if (error instanceof ApiError && error.status === 401) {
            clearUserBookingState();
            commitToken(null);
          } else {
            refreshFailure.current = error;
          }
        }
        return false;
      } finally {
        if (pendingRefresh.current?.generation === current) pendingRefresh.current = null;
      }
    })();
    pendingRefresh.current = { generation: current, promise };
    return promise;
  }, [commitToken]);

  const login = useCallback(async (payload: LoginRequest): Promise<void> => {
    const current = ++generation.current;
    const response = await loginApi(payload);
    if (generation.current !== current) return;
    clearUserBookingState();
    commitToken(response.accessToken);
    publishAuthChange("SIGNED_IN");
  }, [commitToken]);

  const logout = useCallback(async (): Promise<void> => {
    const current = ++generation.current;
    clearUserBookingState();
    commitToken(null);
    setIsInitializing(false);
    publishAuthChange("SIGNED_OUT");
    try {
      await logoutApi();
    } finally {
      // Recheck after the server has invalidated its refresh cookie.
      if (generation.current === current) publishAuthChange("SIGNED_OUT");
    }
  }, [commitToken]);

  useEffect(() => subscribeAuthChanges((type) => {
    const current = ++generation.current;
    clearUserBookingState();
    commitToken(null);
    if (type === "SIGNED_IN") {
      setIsInitializing(true);
      void refreshSession().finally(() => {
        if (generation.current === current) setIsInitializing(false);
      });
    } else setIsInitializing(false);
  }), [commitToken, refreshSession]);

  useEffect(() => {
    setRefreshHandler(async () => {
      const refreshed = await refreshSession();
      if (!refreshed && refreshFailure.current) throw refreshFailure.current;
      return refreshed ? token.current : null;
    });

    setAuthFailureHandler(() => {
      ++generation.current;
      clearUserBookingState();
      commitToken(null);
      setIsInitializing(false);
      publishAuthChange("SIGNED_OUT");
    });

    return () => {
      setRefreshHandler(null);
      setAuthFailureHandler(null);
    };
  }, [commitToken, refreshSession]);

  useEffect(() => {
    let mounted = true;
    const current = generation.current;

    void (async () => {
      try {
        await refreshSession();
      } finally {
        if (mounted && generation.current === current) {
          setIsInitializing(false);
        }
      }
    })();

    return () => {
      mounted = false;
      invalidatePending();
    };
  }, [refreshSession, invalidatePending]);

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
