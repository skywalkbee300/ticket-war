import type { AuthRole } from "@/features/auth/model/types";

export type UserStatus = "ACTIVE" | "INACTIVE" | "DELETED";
export type LegalDocumentType = "TERMS_OF_SERVICE" | "PRIVACY_POLICY" | "MARKETING_NOTICE";

export interface MyAccount {
  userId: number;
  email: string;
  displayName: string | null;
  phoneNumber: string | null;
  role: AuthRole;
  status: UserStatus;
  deactivatedAt: string | null;
  createdAt: string | null;
  updatedAt: string | null;
}

export interface UpdateMyAccountRequest {
  displayName: string | null;
  phoneNumber: string | null;
}

export interface ChangePasswordRequest {
  currentPassword: string;
  newPassword: string;
}

export interface PasswordResetRequest {
  email: string;
}

export interface PasswordResetRequestResponse {
  accepted: boolean;
  expiresInSeconds: number;
}

export interface PasswordResetConfirmRequest {
  resetToken: string;
  newPassword: string;
}

export interface DeactivateAccountRequest {
  reason: string | null;
  maskPersonalData: boolean;
}

export interface AgreementDocument {
  documentType: LegalDocumentType;
  version: string;
  title: string;
  summary: string | null;
  required: boolean;
  effectiveAt: string;
  agreed: boolean;
  agreedAt: string | null;
}

export interface AgreementStatusResponse {
  agreements: AgreementDocument[];
}

export interface UpdateAgreementRequest {
  documentType: LegalDocumentType;
  agreed: boolean;
}

export interface AdminUserItem {
  userId: number;
  email: string;
  displayName: string | null;
  phoneNumberMasked: string | null;
  role: AuthRole;
  status: UserStatus;
  deactivatedAt: string | null;
  createdAt: string | null;
}

export interface AdminUserListResponse {
  users: AdminUserItem[];
}

export interface AdminAccountSearchParams {
  keyword?: string;
  role?: AuthRole | "";
  status?: UserStatus | "";
}

export interface AdminChangeUserRoleRequest {
  role: AuthRole;
  reason: string | null;
}
