package com.ticketwar.backend.bookingops.repository;

import com.ticketwar.backend.bookingops.entity.BookingOpsApprovalRequest;
import com.ticketwar.backend.bookingops.entity.BookingOpsApprovalStatus;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface BookingOpsApprovalRequestRepository
    extends JpaRepository<BookingOpsApprovalRequest, Long> {

  List<BookingOpsApprovalRequest> findAllByOrderByCreatedAtDescIdDesc();

  List<BookingOpsApprovalRequest> findAllByStatusOrderByCreatedAtDescIdDesc(
      BookingOpsApprovalStatus status);
}
