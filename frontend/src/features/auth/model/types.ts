export type AuthRole =
  | "USER"
  | "ADMIN"
  | "OPS_ADMIN"
  | "POLICY_ADMIN"
  | "GATE_ADMIN";

export interface LoginRequest {
  email: string;
  password: string;
}

export interface LoginResponse {
  accessToken: string;
  tokenType: "Bearer";
  expiresIn: number;
}

export interface SignupRequest {
  email: string;
  password: string;
}

export interface SignupResponse {
  userId: number;
  email: string;
  role: string;
}
