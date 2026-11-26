package com.pharmasync.branch.pattern.state;

import com.pharmasync.branch.entity.BatchEntity;
import com.pharmasync.shared.enums.BatchStatus;

public final class BatchStateFactory {
    private BatchStateFactory() {
    }

    public static BatchState from(BatchEntity batch) {
        BatchStatus status = batch.getStatus();
        return switch (status) {
            case ACTIVE -> new ActiveBatchState();
            case QUARANTINED -> new QuarantinedBatchState();
            case RECALLED -> new RecalledBatchState();
            case EXPIRED -> new ExpiredBatchState();
        };
    }
}
