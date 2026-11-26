package com.pharmasync.branch.pattern.strategy;

import com.pharmasync.branch.entity.BatchEntity;
import java.time.LocalDate;
import java.util.List;

/**
 * Strategy pattern interface for selecting batches during POS checkout.
 */
public interface BatchPickingStrategy {
    List<PickedBatchSlice> pickBatches(List<BatchEntity> candidateBatches, int requiredBaseUnits, LocalDate today);
}
