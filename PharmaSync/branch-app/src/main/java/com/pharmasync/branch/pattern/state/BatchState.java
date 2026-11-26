package com.pharmasync.branch.pattern.state;

import com.pharmasync.branch.entity.BatchEntity;
import com.pharmasync.shared.enums.BatchStatus;
import java.time.LocalDate;

/**
 * State pattern interface governing batch eligibility and transitions.
 */
public interface BatchState {
    BatchStatus getStatus();
    boolean isSellable(BatchEntity batch, LocalDate today);
    void deductStock(BatchEntity batch, int units, LocalDate today);
    BatchState recall(BatchEntity batch);
    BatchState quarantine(BatchEntity batch);
    BatchState markExpired(BatchEntity batch);
}
