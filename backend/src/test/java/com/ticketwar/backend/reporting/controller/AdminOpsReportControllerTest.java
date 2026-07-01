package com.ticketwar.backend.reporting.controller;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.ticketwar.backend.global.exception.BusinessException;
import com.ticketwar.backend.global.exception.CommonErrorCode;
import com.ticketwar.backend.global.security.AdminAuthorizationService;
import com.ticketwar.backend.reporting.dto.AdminOpsReportResponseDto;
import com.ticketwar.backend.reporting.dto.AdminOpsReportTotalsDto;
import com.ticketwar.backend.reporting.service.AdminOpsReportService;
import com.ticketwar.backend.reporting.service.AdminPaymentReconciliationService;
import com.ticketwar.backend.reporting.service.AdminSettlementService;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.SimpleGrantedAuthority;

@ExtendWith(MockitoExtension.class)
class AdminOpsReportControllerTest {

  @Mock private AdminOpsReportService adminOpsReportService;
  @Mock private AdminSettlementService adminSettlementService;
  @Mock private AdminPaymentReconciliationService adminPaymentReconciliationService;

  private AdminOpsReportController controller;

  @BeforeEach
  void setUp() {
    controller =
        new AdminOpsReportController(
            adminOpsReportService,
            adminSettlementService,
            adminPaymentReconciliationService,
            new AdminAuthorizationService());
  }

  @Test
  void getReport_shouldReturnOk_whenAuditorAuthorityPresent() {
    Authentication authentication = authentication("ROLE_AUDITOR");
    AdminOpsReportResponseDto responseDto =
        new AdminOpsReportResponseDto(
            null, null, null, new AdminOpsReportTotalsDto(0, 0, 0, 0, 0, 0), List.of());
    when(adminOpsReportService.getReport(null, null, null)).thenReturn(responseDto);

    ResponseEntity<AdminOpsReportResponseDto> response =
        controller.getReport(authentication, null, null, null);

    assertEquals(200, response.getStatusCode().value());
    assertEquals(responseDto, response.getBody());
    verify(adminOpsReportService).getReport(null, null, null);
  }

  @Test
  void getReport_shouldThrowForbidden_whenGateAdminAuthorityPresent() {
    Authentication authentication = authentication("ROLE_GATE_ADMIN");

    BusinessException exception =
        assertThrows(
            BusinessException.class, () -> controller.getReport(authentication, null, null, null));

    assertEquals(CommonErrorCode.FORBIDDEN, exception.getErrorCode());
    verify(adminOpsReportService, never()).getReport(null, null, null);
  }

  private Authentication authentication(String authority) {
    return new UsernamePasswordAuthenticationToken(
        1L, null, List.of(new SimpleGrantedAuthority(authority)));
  }
}
