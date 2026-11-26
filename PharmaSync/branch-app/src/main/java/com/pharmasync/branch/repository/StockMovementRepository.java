package com.pharmasync.branch.repository;

import com.pharmasync.branch.entity.StockMovementEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface StockMovementRepository extends JpaRepository<StockMovementEntity, Long> {
    List<StockMovementEntity> findByBranchIdAndMedicineIdAndBatchNumber(String branchId, String medicineId, String batchNumber);
    List<StockMovementEntity> findByBranchIdOrderByOccurredAtDesc(String branchId);
}
