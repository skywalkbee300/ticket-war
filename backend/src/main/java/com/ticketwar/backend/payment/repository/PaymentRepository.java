package com.ticketwar.backend.payment.repository;

import com.ticketwar.backend.payment.entity.Payment;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import jakarta.persistence.LockModeType;
import java.util.Optional;

public interface PaymentRepository extends JpaRepository<Payment, Long> {

    Optional<Payment> findByIdempotencyKey(String idempotencyKey);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            select p
            from Payment p
            join fetch p.reservation r
            join fetch r.seat s
            join fetch r.game g
            where p.paymentRequestId = :paymentRequestId
            """)
    Optional<Payment> findByPaymentRequestIdForUpdate(@Param("paymentRequestId") String paymentRequestId);
}
