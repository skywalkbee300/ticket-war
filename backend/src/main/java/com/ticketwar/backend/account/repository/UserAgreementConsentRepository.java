package com.ticketwar.backend.account.repository;

import com.ticketwar.backend.account.entity.LegalDocumentType;
import com.ticketwar.backend.account.entity.UserAgreementConsent;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface UserAgreementConsentRepository extends JpaRepository<UserAgreementConsent, Long> {

  @Query(
      """
      select c from UserAgreementConsent c
      where c.user.id = :userId
        and c.id in (
          select max(c2.id) from UserAgreementConsent c2
          where c2.user.id = :userId
          group by c2.documentType
        )
      """)
  List<UserAgreementConsent> findLatestByUserId(@Param("userId") Long userId);

  Optional<UserAgreementConsent> findFirstByUserIdAndDocumentTypeOrderByAgreedAtDescIdDesc(
      Long userId, LegalDocumentType documentType);
}
