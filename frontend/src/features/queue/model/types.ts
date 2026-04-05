export interface QueueTokenRequest {
  gameId: number;
}

export interface QueueTokenResponse {
  queueToken: string;
  gameId: number;
  expiresAt: string;
  activePermits: number;
  maxConcurrentPermits: number;
  tokenHeaderName: string;
}
