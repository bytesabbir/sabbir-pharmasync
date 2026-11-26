package com.pharmasync.branch.pattern.state;

import com.pharmasync.branch.entity.BatchEntity;
import com.pharmasync.shared.enums.BatchStatus;
import java.time.LocalDate;

public class ExpiredBatchState implements BatchState {
    @Override
    public BatchStatus getStatus() { return BatchStatus.EXPIRED; }

    @Override
    public boolean isSellable(BatchEntity batch, LocalDate today) { return false; }

    @Override
    public void deductStock(BatchEntity batch, int units, LocalDate today) {
        throw new IllegalStateException("Cannot sell expired batch: " + batch.getBatchNumber());
    }

    @Override
    public BatchState recall(BatchEntity batch) {
        batch.setStatus(BatchStatus.RECALLED);
        return new RecalledBatchState();
    }

    @Override
    public BatchState quarantine(BatchEntity batch) { return this; }

    @Override
    public BatchState markExpired(BatchEntity batch) { return this; }
}
