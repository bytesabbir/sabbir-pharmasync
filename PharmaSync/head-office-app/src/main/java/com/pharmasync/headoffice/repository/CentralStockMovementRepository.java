package com.pharmasync.headoffice.repository;

import com.pharmasync.headoffice.entity.CentralStockMovementEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface CentralStockMovementRepository extends JpaRepository<CentralStockMovementEntity, Long> {
    List<CentralStockMovementEntity> findByBranchIdAndMedicineIdAndBatchNumber(String branchId, String medicineId, String batchNumber);
}
