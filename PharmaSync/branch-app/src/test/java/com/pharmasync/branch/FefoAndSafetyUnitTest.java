package com.pharmasync.branch;

import com.pharmasync.branch.entity.BatchEntity;
import com.pharmasync.branch.pattern.state.BatchStateFactory;
import com.pharmasync.branch.pattern.strategy.FefoBatchPickingStrategy;
import com.pharmasync.branch.pattern.strategy.PickedBatchSlice;
import com.pharmasync.shared.enums.BatchStatus;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class FefoAndSafetyUnitTest {

    private final FefoBatchPickingStrategy strategy = new FefoBatchPickingStrategy();

    private BatchEntity makeBatch(String number, LocalDate expiry, int qty, BatchStatus status) {
        BatchEntity b = new BatchEntity();
        b.setBatchNumber(number);
        b.setMedicineId("MED-001");
        b.setBranchId("BR-01");
        b.setExpiryDate(expiry);
        b.setQuantityUnits(qty);
        b.setPurchasePrice(new BigDecimal("1.00"));
        b.setSellingPrice(new BigDecimal("1.50"));
        b.setStatus(status);
        return b;
    }

    @Test
    void fefoPicksEarliestEligibleBatchAndSkipsExpiredAndRecalled() {
        LocalDate today = LocalDate.of(2026, 6, 1);
        BatchEntity expired = makeBatch("B-EXP", today.minusDays(5), 50, BatchStatus.ACTIVE);
        BatchEntity recalled = makeBatch("B-REC", today.plusDays(10), 50, BatchStatus.RECALLED);
        BatchEntity earliest = makeBatch("B-EARLY", today.plusDays(30), 20, BatchStatus.ACTIVE);
        BatchEntity later = makeBatch("B-LATE", today.plusDays(120), 40, BatchStatus.ACTIVE);

        List<PickedBatchSlice> slices = strategy.pickBatches(List.of(later, recalled, expired, earliest), 30, today);

        assertEquals(2, slices.size());
        assertEquals("B-EARLY", slices.get(0).batch().getBatchNumber());
        assertEquals(20, slices.get(0).unitsPicked());
        assertEquals("B-LATE", slices.get(1).batch().getBatchNumber());
        assertEquals(10, slices.get(1).unitsPicked());
    }

    @Test
    void statePatternBlocksDeductionOnExpiredAndRecalledBatches() {
        LocalDate today = LocalDate.of(2026, 6, 1);
        BatchEntity expired = makeBatch("B-EXP", today.minusDays(1), 10, BatchStatus.ACTIVE);
        assertThrows(IllegalStateException.class,
                () -> BatchStateFactory.from(expired).deductStock(expired, 1, today));

        BatchEntity active = makeBatch("B-ACT", today.plusDays(60), 10, BatchStatus.ACTIVE);
        BatchStateFactory.from(active).recall(active);
        assertEquals(BatchStatus.RECALLED, active.getStatus());
        assertThrows(IllegalStateException.class,
                () -> BatchStateFactory.from(active).deductStock(active, 1, today));
    }
}
