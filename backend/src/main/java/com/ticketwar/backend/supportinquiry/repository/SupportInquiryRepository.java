package com.ticketwar.backend.supportinquiry.repository;

import com.ticketwar.backend.supportinquiry.entity.SupportInquiry;
import com.ticketwar.backend.supportinquiry.entity.SupportInquiryStatus;
import com.ticketwar.backend.supportinquiry.entity.SupportInquiryType;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface SupportInquiryRepository extends JpaRepository<SupportInquiry, Long> {

  long countByStatusIn(Collection<SupportInquiryStatus> statuses);

  List<SupportInquiry> findByUserIdOrderByCreatedAtDescIdDesc(Long userId);

  Optional<SupportInquiry> findByIdAndUserId(Long id, Long userId);

  @Query(
      """
          select inquiry
          from SupportInquiry inquiry
          where (:status is null or inquiry.status = :status)
            and (:type is null or inquiry.type = :type)
            and (
              :keyword is null
              or lower(inquiry.subject) like lower(concat('%', :keyword, '%'))
              or lower(inquiry.body) like lower(concat('%', :keyword, '%'))
              or lower(coalesce(inquiry.bookingReference, '')) like lower(concat('%', :keyword, '%'))
              or lower(coalesce(inquiry.ticketNumber, '')) like lower(concat('%', :keyword, '%'))
            )
          order by inquiry.createdAt desc, inquiry.id desc
          """)
  List<SupportInquiry> search(
      @Param("status") SupportInquiryStatus status,
      @Param("type") SupportInquiryType type,
      @Param("keyword") String keyword,
      Pageable pageable);
}
