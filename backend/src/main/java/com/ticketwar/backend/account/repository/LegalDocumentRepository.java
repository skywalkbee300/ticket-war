package com.ticketwar.backend.account.repository;

import com.ticketwar.backend.account.entity.LegalDocument;
import com.ticketwar.backend.account.entity.LegalDocumentType;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface LegalDocumentRepository extends JpaRepository<LegalDocument, Long> {
  List<LegalDocument> findByActiveTrueOrderByDocumentTypeAscEffectiveAtDesc();

  Optional<LegalDocument> findFirstByDocumentTypeAndActiveTrueOrderByEffectiveAtDesc(
      LegalDocumentType documentType);
}
