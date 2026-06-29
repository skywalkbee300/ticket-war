export type AuthRole =
  | "USER"
  | "ADMIN"
  | "SUPER_ADMIN"
  | "OPS_ADMIN"
  | "POLICY_ADMIN"
  | "GAME_ADMIN"
  | "SEAT_ADMIN"
  | "PAYMENT_ADMIN"
  | "BOX_OFFICE_ADMIN"
  | "GATE_ADMIN"
  | "AUDITOR";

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
