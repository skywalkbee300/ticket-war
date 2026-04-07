export interface QueueTokenRequest {
  gameId: number;
}

export interface QueueTokenResponse {
  queueToken: string;
  gameId: number;
  expiresAt: string;
  activePermits: number;
  maxConcurrentPermits: number;
  queuePosition: number;
  estimatedWaitSeconds: number;
  tokenHeaderName: string;
}

export interface QueueStatusResponse {
  gameId: number;
  activePermits: number;
  maxConcurrentPermits: number;
  availablePermits: number;
  queuePosition: number;
  estimatedWaitSeconds: number;
  tokenHeaderName: string;
}
