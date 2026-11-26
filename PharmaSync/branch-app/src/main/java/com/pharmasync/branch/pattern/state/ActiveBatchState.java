package com.pharmasync.branch.pattern.state;

import com.pharmasync.branch.entity.BatchEntity;
import com.pharmasync.shared.enums.BatchStatus;
import java.time.LocalDate;

public class ActiveBatchState implements BatchState {
    @Override
    public BatchStatus getStatus() {
        return BatchStatus.ACTIVE;
    }

    @Override
    public boolean isSellable(BatchEntity batch, LocalDate today) {
        return batch.getQuantityUnits() > 0 && !batch.getExpiryDate().isBefore(today);
    }

    @Override
    public void deductStock(BatchEntity batch, int units, LocalDate today) {
        if (batch.getExpiryDate().isBefore(today)) {
            batch.setStatus(BatchStatus.EXPIRED);
            throw new IllegalStateException("Cannot sell expired batch: " + batch.getBatchNumber());
        }
        if (batch.getQuantityUnits() < units) {
            throw new IllegalStateException("Insufficient stock in batch: " + batch.getBatchNumber());
        }
        batch.setQuantityUnits(batch.getQuantityUnits() - units);
    }

    @Override
    public BatchState recall(BatchEntity batch) {
        batch.setStatus(BatchStatus.RECALLED);
        return new RecalledBatchState();
    }

    @Override
    public BatchState quarantine(BatchEntity batch) {
        batch.setStatus(BatchStatus.QUARANTINED);
        return new QuarantinedBatchState();
    }

    @Override
    public BatchState markExpired(BatchEntity batch) {
        batch.setStatus(BatchStatus.EXPIRED);
        return new ExpiredBatchState();
    }
}
