package com.pharmasync.headoffice.repository;

import com.pharmasync.headoffice.entity.CentralBatchEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

public interface CentralBatchRepository extends JpaRepository<CentralBatchEntity, Long> {
    Optional<CentralBatchEntity> findByBranchIdAndBatchNumber(String branchId, String batchNumber);
    List<CentralBatchEntity> findByBatchNumber(String batchNumber);
    List<CentralBatchEntity> findByBranchId(String branchId);
    List<CentralBatchEntity> findByExpiryDateBetweenOrderByExpiryDateAsc(LocalDate start, LocalDate end);
    List<CentralBatchEntity> findAllByOrderByExpiryDateAsc();
}
