package com.ticketwar.backend.membership.dto;

import java.util.List;

public record MyMembershipListResponseDto(List<MembershipSubscriptionResponseDto> memberships) {}
