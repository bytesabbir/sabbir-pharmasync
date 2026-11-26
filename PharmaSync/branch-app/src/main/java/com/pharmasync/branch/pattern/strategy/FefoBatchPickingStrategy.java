package com.pharmasync.branch.pattern.strategy;

import com.pharmasync.branch.entity.BatchEntity;
import com.pharmasync.branch.pattern.state.BatchState;
import com.pharmasync.branch.pattern.state.BatchStateFactory;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * FEFO (First-Expiry-First-Out) Strategy:
 * Picks earliest-expiring ACTIVE, non-expired, non-recalled batches first.
 */
@Component
public class FefoBatchPickingStrategy implements BatchPickingStrategy {

    @Override
    public List<PickedBatchSlice> pickBatches(List<BatchEntity> candidateBatches, int requiredBaseUnits, LocalDate today) {
        if (requiredBaseUnits <= 0) {
            throw new IllegalArgumentException("Requested units must be positive");
        }

        List<BatchEntity> eligible = candidateBatches.stream()
                .filter(b -> {
                    BatchState state = BatchStateFactory.from(b);
                    return state.isSellable(b, today);
                })
                .sorted(Comparator.comparing(BatchEntity::getExpiryDate)
                        .thenComparing(BatchEntity::getBatchNumber))
                .toList();

        int remaining = requiredBaseUnits;
        List<PickedBatchSlice> slices = new ArrayList<>();

        for (BatchEntity batch : eligible) {
            if (remaining == 0) {
                break;
            }
            int take = Math.min(remaining, batch.getQuantityUnits());
            if (take > 0) {
                slices.add(new PickedBatchSlice(batch, take));
                remaining -= take;
            }
        }

        if (remaining > 0) {
            int available = eligible.stream().mapToInt(BatchEntity::getQuantityUnits).sum();
            throw new IllegalStateException(
                    "Insufficient safe stock (FEFO). Requested " + requiredBaseUnits + " units, available safe stock: " + available);
        }

        return slices;
    }
}
