export type TrafficBlockTargetType = "IP" | "USER" | string;

export interface AdminTrafficBlockRule {
  blockId: number | null;
  targetType: TrafficBlockTargetType;
  targetValue: string;
  reason: string;
  riskScore: number;
  active: boolean;
  expiresAt: string | null;
  createdBy: number | null;
  createdAt: string;
  releasedBy: number | null;
  releasedAt: string | null;
  releaseReason: string | null;
}

export interface AdminTrafficBlockRuleListResponse {
  blocks: AdminTrafficBlockRule[];
}

export interface AdminTrafficBlockRuleRequest {
  targetType: "IP" | "USER";
  targetValue: string;
  reason: string;
  expiresInSeconds?: number;
}

export interface AdminTrafficBlockReleaseRequest {
  reason: string;
}
