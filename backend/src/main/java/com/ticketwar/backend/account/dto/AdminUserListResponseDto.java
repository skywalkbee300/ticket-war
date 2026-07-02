package com.ticketwar.backend.account.dto;

import java.util.List;

public record AdminUserListResponseDto(List<AdminUserItemResponseDto> users) {}
