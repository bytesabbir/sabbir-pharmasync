package com.pharmasync.headoffice.repository;

import com.pharmasync.headoffice.entity.CentralSaleEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

public interface CentralSaleRepository extends JpaRepository<CentralSaleEntity, UUID> {
    List<CentralSaleEntity> findAllByOrderBySoldAtDesc();
    List<CentralSaleEntity> findBySoldAtAfter(Instant after);
}
