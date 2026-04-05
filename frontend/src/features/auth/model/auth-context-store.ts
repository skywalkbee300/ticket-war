import { createContext } from "react";

import type { AuthRole, LoginRequest } from "@/features/auth/model/types";

export interface AuthContextValue {
  accessToken: string | null;
  role: AuthRole | null;
  isAuthenticated: boolean;
  isInitializing: boolean;
  login: (payload: LoginRequest) => Promise<void>;
  logout: () => Promise<void>;
  refreshSession: () => Promise<boolean>;
}

export const AuthContext = createContext<AuthContextValue | null>(null);
