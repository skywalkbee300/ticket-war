package com.ticketwar.backend.payment.repository;

import com.ticketwar.backend.payment.entity.Payment;
import com.ticketwar.backend.payment.entity.PaymentStatus;
import com.ticketwar.backend.reservation.entity.ReservationStatus;
import jakarta.persistence.LockModeType;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface PaymentRepository extends JpaRepository<Payment, Long> {

  Optional<Payment> findByIdempotencyKey(String idempotencyKey);

  @Query(
      """
            select p
            from Payment p
            join fetch p.reservation r
            where r.id in :reservationIds
            order by p.id desc
            """)
  List<Payment> findHistoryByReservationIds(@Param("reservationIds") List<Long> reservationIds);

  @Query(
      """
            select p
            from Payment p
            join fetch p.reservation r
            join fetch r.seat s
            join fetch r.game g
            where p.paymentRequestId = :paymentRequestId
            """)
  Optional<Payment> findByPaymentRequestId(@Param("paymentRequestId") String paymentRequestId);

  @Query(
      """
            select p
            from Payment p
            join fetch p.reservation r
            join fetch r.seat s
            join fetch r.game g
            where p.paymentRequestId in :paymentRequestIds
            """)
  List<Payment> findByPaymentRequestIds(@Param("paymentRequestIds") List<String> paymentRequestIds);

  @Lock(LockModeType.PESSIMISTIC_WRITE)
  @Query(
      """
            select p
            from Payment p
            join fetch p.reservation r
            join fetch r.seat s
            join fetch r.game g
            where p.paymentRequestId = :paymentRequestId
            """)
  Optional<Payment> findByPaymentRequestIdForUpdate(
      @Param("paymentRequestId") String paymentRequestId);

  @Lock(LockModeType.PESSIMISTIC_WRITE)
  @Query(
      """
            select p
            from Payment p
            join fetch p.reservation r
            join fetch r.seat s
            join fetch r.game g
            where p.paymentRequestId in :paymentRequestIds
            """)
  List<Payment> findByPaymentRequestIdsForUpdate(
      @Param("paymentRequestIds") List<String> paymentRequestIds);

  @Query(
      """
            select p
            from Payment p
            join fetch p.reservation r
            join fetch r.seat s
            join fetch r.game g
            where r.userId = :userId
              and p.status = com.ticketwar.backend.payment.entity.PaymentStatus.SUCCESS
              and r.status = com.ticketwar.backend.reservation.entity.ReservationStatus.CONFIRMED
              and (:gameId is null or g.id = :gameId)
            order by p.respondedAt desc, p.id desc
            """)
  List<Payment> findRefundableCandidates(
      @Param("userId") Long userId, @Param("gameId") Long gameId);

  @Query(
      """
            select p
            from Payment p
            join fetch p.reservation r
            join fetch r.seat s
            join fetch r.game g
            where g.id = :gameId
              and p.status in :paymentStatuses
              and r.status in :reservationStatuses
            order by p.id asc
            """)
  List<Payment> findGameCancellationCandidates(
      @Param("gameId") Long gameId,
      @Param("paymentStatuses") List<PaymentStatus> paymentStatuses,
      @Param("reservationStatuses") List<ReservationStatus> reservationStatuses);

  @Query(
      """
            select p
            from Payment p
            join fetch p.reservation r
            join fetch r.seat s
            join fetch r.game g
            where g.id in :gameIds
              and p.status in :statuses
            """)
  List<Payment> findOpsReportPayments(
      @Param("gameIds") Collection<Long> gameIds,
      @Param("statuses") Collection<PaymentStatus> statuses);

  @Query(
      """
            select p
            from Payment p
            join fetch p.reservation r
            join fetch r.seat s
            join fetch r.game g
            where (:gameId is null or g.id = :gameId)
              and (:from is null or p.requestedAt >= :from)
              and (:to is null or p.requestedAt <= :to)
            order by p.requestedAt asc, p.id asc
            """)
  List<Payment> findReconciliationPayments(
      @Param("gameId") Long gameId,
      @Param("from") java.time.OffsetDateTime from,
      @Param("to") java.time.OffsetDateTime to);
}
