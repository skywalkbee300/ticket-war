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
          where (:from is null or log.createdAt >= :from)
            and (:to is null or log.createdAt <= :to)
            and (:action is null or log.action = :action)
            and (
              :keyword is null
              or lower(log.actorRole) like lower(concat('%', :keyword, '%'))
              or lower(log.action) like lower(concat('%', :keyword, '%'))
              or lower(log.targetType) like lower(concat('%', :keyword, '%'))
              or lower(log.targetId) like lower(concat('%', :keyword, '%'))
              or lower(coalesce(log.reason, '')) like lower(concat('%', :keyword, '%'))
              or lower(coalesce(log.traceId, '')) like lower(concat('%', :keyword, '%'))
            )
          order by log.createdAt desc, log.id desc
          """)
  Page<AdminAuditLog> search(
      @Param("from") OffsetDateTime from,
      @Param("to") OffsetDateTime to,
      @Param("action") String action,
      @Param("keyword") String keyword,
      Pageable pageable);
}
