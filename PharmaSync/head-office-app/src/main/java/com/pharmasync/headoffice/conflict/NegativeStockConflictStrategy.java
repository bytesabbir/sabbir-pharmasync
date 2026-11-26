package com.pharmasync.headoffice.conflict;

import com.pharmasync.headoffice.entity.CentralBatchEntity;
import com.pharmasync.headoffice.entity.ConflictRecordEntity;
import com.pharmasync.headoffice.entity.StockCountTaskEntity;
import com.pharmasync.headoffice.repository.ConflictRecordRepository;
import com.pharmasync.headoffice.repository.StockCountTaskRepository;
import com.pharmasync.shared.enums.ConflictType;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

/**
 * Conflict 2: Negative Stock After Synchronization.
 * Does NOT silently overwrite stock; creates a StockCountTask and flags the inventory discrepancy.
 */
@Component
public class NegativeStockConflictStrategy implements ConflictResolutionStrategy<CentralBatchEntity> {

    private final ConflictRecordRepository conflictRecordRepository;
    private final StockCountTaskRepository stockCountTaskRepository;

    public NegativeStockConflictStrategy(
            ConflictRecordRepository conflictRecordRepository,
            StockCountTaskRepository stockCountTaskRepository) {
        this.conflictRecordRepository = conflictRecordRepository;
        this.stockCountTaskRepository = stockCountTaskRepository;
    }

    @Override
    public Optional<ConflictRecordEntity> evaluateAndResolve(CentralBatchEntity batch) {
        if (batch.getQuantityUnits() >= 0) {
            return Optional.empty();
        }
        batch.setDiscrepancyFlagged(true);

        StockCountTaskEntity task = new StockCountTaskEntity();
        task.setTaskId(UUID.randomUUID());
        task.setBranchId(batch.getBranchId());
        task.setMedicineId(batch.getMedicineId());
        task.setBatchNumber(batch.getBatchNumber());
        task.setNegativeStockUnits(batch.getQuantityUnits());
        task.setReason("Concurrent sync operations produced negative stock (" + batch.getQuantityUnits() + " units). Physical count required.");
        task.setCreatedAt(Instant.now());
        stockCountTaskRepository.save(task);

        ConflictRecordEntity record = new ConflictRecordEntity();
        record.setConflictId(UUID.randomUUID());
        record.setBranchId(batch.getBranchId());
        record.setConflictType(ConflictType.NEGATIVE_STOCK);
        record.setMedicineId(batch.getMedicineId());
        record.setBatchNumber(batch.getBatchNumber());
        record.setAffectedUnits(Math.abs(batch.getQuantityUnits()));
        record.setFinancialDifference(BigDecimal.ZERO);
        record.setDescription("Negative stock detected after sync (" + batch.getQuantityUnits() + " units). Stock-count task created: " + task.getTaskId());
        record.setDetectedAt(Instant.now());
        return Optional.of(conflictRecordRepository.save(record));
    }
}
