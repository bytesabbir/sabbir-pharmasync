package com.pharmasync.branch.repository;

import com.pharmasync.branch.entity.BatchEntity;
import com.pharmasync.shared.enums.BatchStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

public interface BatchRepository extends JpaRepository<BatchEntity, Long> {
    Optional<BatchEntity> findByBranchIdAndBatchNumber(String branchId, String batchNumber);
    List<BatchEntity> findByBranchIdAndMedicineIdOrderByExpiryDateAsc(String branchId, String medicineId);
    List<BatchEntity> findByBranchIdAndMedicineIdAndStatusAndQuantityUnitsGreaterThanOrderByExpiryDateAsc(
            String branchId, String medicineId, BatchStatus status, int minQty);
    List<BatchEntity> findByBranchIdAndExpiryDateBetweenOrderByExpiryDateAsc(
            String branchId, LocalDate start, LocalDate end);
    List<BatchEntity> findByBranchIdOrderByExpiryDateAsc(String branchId);
    List<BatchEntity> findByBatchNumber(String batchNumber);
}
