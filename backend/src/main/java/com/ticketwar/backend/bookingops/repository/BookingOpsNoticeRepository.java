package com.ticketwar.backend.bookingops.repository;

import com.ticketwar.backend.bookingops.entity.BookingOpsNotice;
import com.ticketwar.backend.bookingops.entity.BookingOpsNoticeTargetScreen;
import java.time.OffsetDateTime;
import java.util.Collection;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface BookingOpsNoticeRepository extends JpaRepository<BookingOpsNotice, Long> {

  List<BookingOpsNotice> findAllByOrderByPriorityDescIdDesc();

  List<BookingOpsNotice>
      findAllByActiveTrueAndTargetScreenInAndStartsAtLessThanEqualAndEndsAtGreaterThanEqualOrderByPriorityDescIdDesc(
          Collection<BookingOpsNoticeTargetScreen> targetScreens,
          OffsetDateTime startsAt,
          OffsetDateTime endsAt);
}
