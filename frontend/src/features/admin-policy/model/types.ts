export interface AdminStadiumPolicy {
  stadiumName: string;
  maxTicketsPerUserPerGame: number;
  openMinutesBeforeGame: number;
  closeMinutesBeforeGame: number;
  cancellationDeadlineMinutesBeforeGame: number;
  policySource: "DEFAULT" | "STADIUM_OVERRIDE" | string;
  updatedBy: number | null;
  updatedAt: string | null;
}

export interface AdminUpsertStadiumPolicyRequest {
  stadiumName: string;
  maxTicketsPerUserPerGame: number;
  openMinutesBeforeGame: number;
  closeMinutesBeforeGame: number;
  cancellationDeadlineMinutesBeforeGame: number;
}
