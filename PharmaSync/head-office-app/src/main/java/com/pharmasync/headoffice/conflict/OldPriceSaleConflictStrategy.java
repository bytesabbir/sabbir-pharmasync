package com.pharmasync.headoffice.conflict;

import com.pharmasync.headoffice.entity.BranchEntity;
import com.pharmasync.headoffice.entity.ConflictRecordEntity;
import com.pharmasync.headoffice.entity.RegionalPriceListEntity;
import com.pharmasync.headoffice.repository.BranchRepository;
import com.pharmasync.headoffice.repository.ConflictRecordRepository;
import com.pharmasync.headoffice.repository.RegionalPriceListRepository;
import com.pharmasync.shared.dto.SaleItemDto;
import com.pharmasync.shared.dto.SaleRequestDto;
import com.pharmasync.shared.enums.ConflictType;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

/**
 * Conflict 1: Old Price Sale.
 * Sale remains valid, original sale price is preserved, and price difference is reported.
 */
@Component
public class OldPriceSaleConflictStrategy implements ConflictResolutionStrategy<OldPriceSaleConflictStrategy.SaleItemContext> {

    public record SaleItemContext(SaleRequestDto sale, SaleItemDto item) {}

    private final BranchRepository branchRepository;
    private final RegionalPriceListRepository priceListRepository;
    private final ConflictRecordRepository conflictRecordRepository;

    public OldPriceSaleConflictStrategy(
            BranchRepository branchRepository,
            RegionalPriceListRepository priceListRepository,
            ConflictRecordRepository conflictRecordRepository) {
        this.branchRepository = branchRepository;
        this.priceListRepository = priceListRepository;
        this.conflictRecordRepository = conflictRecordRepository;
    }

    @Override
    public Optional<ConflictRecordEntity> evaluateAndResolve(SaleItemContext ctx) {
        String region = branchRepository.findById(ctx.sale().branchId())
                .map(BranchEntity::getRegionCode)
                .orElse("DHAKA");

        Optional<RegionalPriceListEntity> centralPriceOpt = priceListRepository
                .findByRegionCodeAndMedicineId(region, ctx.item().medicineId());

        if (centralPriceOpt.isEmpty()) {
            return Optional.empty();
        }

        RegionalPriceListEntity centralPrice = centralPriceOpt.get();
        // Only flag if central price was updated BEFORE the offline sale occurred and prices differ
        if (centralPrice.getEffectiveAt().isBefore(ctx.sale().soldAt())
                && centralPrice.getTabletPrice().compareTo(ctx.item().unitPrice()) != 0) {

            BigDecimal diffPerUnit = centralPrice.getTabletPrice().subtract(ctx.item().unitPrice());
            BigDecimal totalDiff = diffPerUnit.multiply(BigDecimal.valueOf(ctx.item().baseUnitsDeducted()));

            ConflictRecordEntity record = new ConflictRecordEntity();
            record.setConflictId(UUID.randomUUID());
            record.setBranchId(ctx.sale().branchId());
            record.setConflictType(ConflictType.OLD_PRICE_SALE);
            record.setMedicineId(ctx.item().medicineId());
            record.setBatchNumber(ctx.item().batchNumber());
            record.setReferenceReceipt(ctx.sale().receiptNumber());
            record.setAffectedUnits(ctx.item().baseUnitsDeducted());
            record.setFinancialDifference(totalDiff);
            record.setDescription("Offline sale kept valid at original price " + ctx.item().unitPrice()
                    + " (central price " + centralPrice.getTabletPrice() + " effective since " + centralPrice.getEffectiveAt() + ").");
            record.setDetectedAt(Instant.now());
            return Optional.of(conflictRecordRepository.save(record));
        }
        return Optional.empty();
    }
}
