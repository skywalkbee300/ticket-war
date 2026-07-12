package com.ticketwar.backend.admin.audit.repository;

import com.ticketwar.backend.admin.audit.entity.AdminAuditLog;
import java.time.OffsetDateTime;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface AdminAuditLogRepository extends JpaRepository<AdminAuditLog, Long> {

  @Query(
      """
          select log
          from AdminAuditLog log
          where log.createdAt >= :from
            and log.createdAt <= :to
            and (:action = '' or log.action = :action)
          order by log.createdAt desc, log.id desc
          """)
  Page<AdminAuditLog> searchWithoutKeyword(
      @Param("from") OffsetDateTime from,
      @Param("to") OffsetDateTime to,
      @Param("action") String action,
      Pageable pageable);

  @Query(
      """
          select log
          from AdminAuditLog log
          where log.createdAt >= :from
            and log.createdAt <= :to
            and (:action = '' or log.action = :action)
            and (
              lower(log.actorRole) like lower(concat('%', :keyword, '%'))
              or lower(log.action) like lower(concat('%', :keyword, '%'))
              or lower(log.targetType) like lower(concat('%', :keyword, '%'))
              or lower(log.targetId) like lower(concat('%', :keyword, '%'))
              or lower(coalesce(log.reason, '')) like lower(concat('%', :keyword, '%'))
              or lower(coalesce(log.traceId, '')) like lower(concat('%', :keyword, '%'))
            )
          order by log.createdAt desc, log.id desc
          """)
  Page<AdminAuditLog> searchWithKeyword(
      @Param("from") OffsetDateTime from,
      @Param("to") OffsetDateTime to,
      @Param("action") String action,
      @Param("keyword") String keyword,
      Pageable pageable);
}
