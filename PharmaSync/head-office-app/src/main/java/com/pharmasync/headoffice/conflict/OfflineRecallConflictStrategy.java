package com.pharmasync.headoffice.conflict;

import com.pharmasync.headoffice.entity.ConflictRecordEntity;
import com.pharmasync.headoffice.entity.RecallEntity;
import com.pharmasync.headoffice.repository.ConflictRecordRepository;
import com.pharmasync.headoffice.repository.RecallRepository;
import com.pharmasync.shared.dto.SaleItemDto;
import com.pharmasync.shared.dto.SaleRequestDto;
import com.pharmasync.shared.enums.ConflictType;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

/**
 * Conflict 3: Recall During Offline Period.
 * Flags offline sales occurring after the central recall timestamp and reports affected quantity.
 */
@Component
public class OfflineRecallConflictStrategy implements ConflictResolutionStrategy<OldPriceSaleConflictStrategy.SaleItemContext> {

    private final RecallRepository recallRepository;
    private final ConflictRecordRepository conflictRecordRepository;

    public OfflineRecallConflictStrategy(
            RecallRepository recallRepository,
            ConflictRecordRepository conflictRecordRepository) {
        this.recallRepository = recallRepository;
        this.conflictRecordRepository = conflictRecordRepository;
    }

    @Override
    public Optional<ConflictRecordEntity> evaluateAndResolve(OldPriceSaleConflictStrategy.SaleItemContext ctx) {
        SaleRequestDto sale = ctx.sale();
        SaleItemDto item = ctx.item();

        Optional<RecallEntity> recallOpt = recallRepository.findByBatchNumber(item.batchNumber());
        if (recallOpt.isEmpty()) {
            return Optional.empty();
        }
        RecallEntity recall = recallOpt.get();
        if (sale.soldAt().isAfter(recall.getRecalledAt())) {
            ConflictRecordEntity record = new ConflictRecordEntity();
            record.setConflictId(UUID.randomUUID());
            record.setBranchId(sale.branchId());
            record.setConflictType(ConflictType.OFFLINE_RECALL_SALE);
            record.setMedicineId(item.medicineId());
            record.setBatchNumber(item.batchNumber());
            record.setReferenceReceipt(sale.receiptNumber());
            record.setAffectedUnits(item.baseUnitsDeducted());
            record.setFinancialDifference(item.lineTotal());
            record.setDescription("Offline sale occurred at " + sale.soldAt() + " AFTER central recall at "
                    + recall.getRecalledAt() + " (" + recall.getReason() + ").");
            record.setDetectedAt(Instant.now());
            return Optional.of(conflictRecordRepository.save(record));
        }
        return Optional.empty();
    }
}
