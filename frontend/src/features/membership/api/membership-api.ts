import { request } from "@/shared/api/http-client";
import type {
  MembershipPlanListResponse,
  MembershipSubscribeRequest,
  MembershipSubscription,
  MyMembershipListResponse,
  SeasonPassPortalResponse,
} from "@/features/membership/model/types";

export function getMembershipPlansApi(): Promise<MembershipPlanListResponse> {
  return request<MembershipPlanListResponse>("/api/v1/memberships/plans", {
    auth: true,
  });
}

export function getMyMembershipsApi(): Promise<MyMembershipListResponse> {
  return request<MyMembershipListResponse>("/api/v1/memberships/me", {
    auth: true,
  });
}

export function subscribeMembershipApi(
  payload: MembershipSubscribeRequest
): Promise<MembershipSubscription> {
  return request<MembershipSubscription>("/api/v1/memberships/subscriptions", {
    method: "POST",
    body: payload,
    auth: true,
  });
}

export function getSeasonPassPortalApi(): Promise<SeasonPassPortalResponse> {
  return request<SeasonPassPortalResponse>("/api/v1/memberships/season-pass/tickets", {
    auth: true,
  });
}
