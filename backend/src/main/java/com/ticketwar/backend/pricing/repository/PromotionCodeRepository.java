package com.ticketwar.backend.pricing.repository;

import com.ticketwar.backend.pricing.entity.PromotionCode;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface PromotionCodeRepository extends JpaRepository<PromotionCode, Long> {

  Optional<PromotionCode> findByCodeIgnoreCase(String code);

  List<PromotionCode> findAllByOrderByIdDesc();
}
