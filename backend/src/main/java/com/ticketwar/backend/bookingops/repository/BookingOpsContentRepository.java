package com.ticketwar.backend.bookingops.repository;

import com.ticketwar.backend.bookingops.entity.BookingOpsContent;
import com.ticketwar.backend.bookingops.entity.BookingOpsNoticeTargetScreen;
import java.util.Collection;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface BookingOpsContentRepository extends JpaRepository<BookingOpsContent, Long> {

  List<BookingOpsContent> findAllByOrderByPriorityDescIdDesc();

  List<BookingOpsContent> findAllByActiveTrueAndTargetScreenInOrderByPriorityDescIdDesc(
      Collection<BookingOpsNoticeTargetScreen> targetScreens);
}
