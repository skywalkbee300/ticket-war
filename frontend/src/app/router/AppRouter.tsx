import { BrowserRouter, Navigate, Route, Routes } from "react-router";
import { AdminConsoleLayout } from "@/app/layout/AdminConsoleLayout";
import { ServiceLayout } from "@/app/layout/ServiceLayout";
import { BookingWindowLayout } from "@/app/layout/BookingWindowLayout";
import { AdminRoute } from "@/app/router/AdminRoute";
import { ProtectedRoute } from "@/app/router/ProtectedRoute";
import { PublicOnlyRoute } from "@/app/router/PublicOnlyRoute";
import { HomePage } from "@/pages/HomePage";
import { AdminAccountPage } from "@/pages/admin/AdminAccountPage";
import { AdminGameSeatPage } from "@/pages/admin/AdminGameSeatPage";
import { AdminAuditLogPage } from "@/pages/admin/AdminAuditLogPage";
import { AdminBookingOpsPage } from "@/pages/admin/AdminBookingOpsPage";
import { AdminOpsPage } from "@/pages/admin/AdminOpsPage";
import { AdminOpsReportPage } from "@/pages/admin/AdminOpsReportPage";
import { AdminPolicyPage } from "@/pages/admin/AdminPolicyPage";
import { AdminPricingPage } from "@/pages/admin/AdminPricingPage";
import { AdminCouponsPage } from "@/pages/admin/AdminCouponsPage";
import { AdminSalesChannelPage } from "@/pages/admin/AdminSalesChannelPage";
import { AdminSupportPage } from "@/pages/admin/AdminSupportPage";
import { AdminTrafficSecurityPage } from "@/pages/admin/AdminTrafficSecurityPage";
import { TicketCheckInPage } from "@/pages/admin/TicketCheckInPage";
import { LoginPage } from "@/pages/auth/LoginPage";
import { SignupPage } from "@/pages/auth/SignupPage";
import { MyBookingsPage } from "@/pages/booking/MyBookingsPage";
import { GroupBookingPage } from "@/pages/group-booking/GroupBookingPage";
import { MembershipPage } from "@/pages/membership/MembershipPage";
import { SeasonPassPortalPage } from "@/pages/membership/SeasonPassPortalPage";
import { MyPage } from "@/pages/my/MyPage";
import { MyCouponsPage } from "@/pages/coupon/MyCouponsPage";
import { MyNotificationsPage } from "@/pages/notification/MyNotificationsPage";
import { PaymentCheckoutPage } from "@/pages/payment/PaymentCheckoutPage";
import { PaymentCompletePage } from "@/pages/payment/PaymentCompletePage";
import { PaymentCheckoutSandboxPage } from "@/pages/payment/PaymentCheckoutSandboxPage";
import { PaymentCheckoutTossPage } from "@/pages/payment/PaymentCheckoutTossPage";
import { SeatPage } from "@/pages/seat/SeatPage";
import { SportsPage } from "@/pages/SportsPage";
import { SupportPage } from "@/pages/support/SupportPage";
import { MyTicketsPage } from "@/pages/ticket/MyTicketsPage";
import { TicketDetailPage } from "@/pages/ticket/TicketDetailPage";
import { TransactionsPage } from "@/pages/transaction/TransactionsPage";

export function AppRouter() {
  return (
    <BrowserRouter>
      <Routes>
        <Route element={<PublicOnlyRoute />}>
          <Route path="/login" element={<LoginPage />} />
          <Route path="/signup" element={<SignupPage />} />
        </Route>

        <Route element={<ServiceLayout />}>
          <Route path="/" element={<HomePage />} />
          <Route path="/sports" element={<SportsPage />} />
        </Route>

        <Route element={<ProtectedRoute />}>
          <Route element={<BookingWindowLayout />}>
            <Route path="/seat-window/games/:gameId" element={<SeatPage />} />
          </Route>

          <Route element={<ServiceLayout />}>
            <Route path="/games/:gameId/seats" element={<SeatPage />} />
            <Route path="/payments/checkout/sandbox" element={<PaymentCheckoutSandboxPage />} />
            <Route path="/payments/checkout/toss" element={<PaymentCheckoutTossPage />} />
            <Route path="/payments/checkout" element={<PaymentCheckoutPage />} />
            <Route path="/payments/complete" element={<PaymentCompletePage />} />
            <Route path="/bookings" element={<MyBookingsPage />} />
            <Route path="/my" element={<MyPage />} />
            <Route path="/coupons" element={<MyCouponsPage />} />
            <Route path="/transactions" element={<TransactionsPage />} />
            <Route path="/group-bookings" element={<GroupBookingPage />} />
            <Route path="/memberships" element={<MembershipPage />} />
            <Route path="/memberships/season-pass" element={<SeasonPassPortalPage />} />
            <Route path="/notifications" element={<MyNotificationsPage />} />
            <Route path="/support" element={<SupportPage />} />
            <Route path="/tickets" element={<MyTicketsPage />} />
            <Route path="/tickets/:ticketNumber" element={<TicketDetailPage />} />
          </Route>

          <Route element={<AdminConsoleLayout />}>
            <Route element={<AdminRoute requiredRoles={["POLICY_ADMIN"]} />}>
              <Route path="/admin/policies" element={<AdminPolicyPage />} />
            </Route>
            <Route element={<AdminRoute requiredRoles={["POLICY_ADMIN", "GAME_ADMIN"]} />}>
              <Route path="/admin/pricing" element={<AdminPricingPage />} />
              <Route path="/admin/coupons" element={<AdminCouponsPage />} />
            </Route>
            <Route
              element={<AdminRoute requiredRoles={["GAME_ADMIN", "POLICY_ADMIN", "SEAT_ADMIN"]} />}
            >
              <Route path="/admin/games" element={<AdminGameSeatPage />} />
            </Route>
            <Route element={<AdminRoute requiredRoles={["OPS_ADMIN", "PAYMENT_ADMIN"]} />}>
              <Route path="/admin/ops" element={<AdminOpsPage />} />
            </Route>
            <Route element={<AdminRoute requiredRoles={["OPS_ADMIN", "AUDITOR"]} />}>
              <Route path="/admin/traffic-security" element={<AdminTrafficSecurityPage />} />
            </Route>
            <Route element={<AdminRoute requiredRoles={["OPS_ADMIN", "AUDITOR"]} />}>
              <Route path="/admin/support" element={<AdminSupportPage />} />
            </Route>
            <Route
              element={<AdminRoute requiredRoles={["OPS_ADMIN", "PAYMENT_ADMIN", "AUDITOR"]} />}
            >
              <Route path="/admin/reports/ops" element={<AdminOpsReportPage />} />
            </Route>
            <Route
              element={
                <AdminRoute requiredRoles={["OPS_ADMIN", "PAYMENT_ADMIN", "BOX_OFFICE_ADMIN"]} />
              }
            >
              <Route path="/admin/sales-channels" element={<AdminSalesChannelPage />} />
            </Route>
            <Route element={<AdminRoute requiredRoles={["AUDITOR", "OPS_ADMIN"]} />}>
              <Route path="/admin/audit-logs" element={<AdminAuditLogPage />} />
            </Route>
            <Route
              element={
                <AdminRoute
                  requiredRoles={[
                    "OPS_ADMIN",
                    "GAME_ADMIN",
                    "POLICY_ADMIN",
                    "SEAT_ADMIN",
                    "AUDITOR",
                  ]}
                />
              }
            >
              <Route path="/admin/booking-ops" element={<AdminBookingOpsPage />} />
            </Route>
            <Route element={<AdminRoute requiredRoles={["SUPER_ADMIN"]} />}>
              <Route path="/admin/accounts" element={<AdminAccountPage />} />
            </Route>
            <Route element={<AdminRoute requiredRoles={["GATE_ADMIN"]} />}>
              <Route path="/admin/tickets/check-in" element={<TicketCheckInPage />} />
            </Route>
          </Route>
        </Route>

        <Route path="*" element={<Navigate to="/" replace />} />
      </Routes>
    </BrowserRouter>
  );
}
