import { useContext } from "react";

import { AuthContext, type AuthContextValue } from "@/features/auth/model/auth-context-store";

export function useAuth(): AuthContextValue {
  const context = useContext(AuthContext);
  if (!context) {
    throw new Error("AuthProvider 내부에서 useAuth를 사용해야 합니다.");
  }
  return context;
}
