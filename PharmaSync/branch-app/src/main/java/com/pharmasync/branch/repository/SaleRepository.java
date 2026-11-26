package com.pharmasync.branch.repository;

import com.pharmasync.branch.entity.SaleEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface SaleRepository extends JpaRepository<SaleEntity, UUID> {
    Optional<SaleEntity> findByReceiptNumber(String receiptNumber);
    List<SaleEntity> findAllByOrderBySoldAtDesc();
    List<SaleEntity> findBySoldAtAfter(Instant after);
}
