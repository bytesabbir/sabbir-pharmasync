package com.pharmasync.branch.pattern.observer;

import com.pharmasync.shared.dto.PriceUpdateDto;
import com.pharmasync.shared.dto.RecallDto;

/**
 * Observer pattern interface for distributing central price updates and recall notifications.
 */
public interface BranchCatalogueObserver {
    void onPriceUpdated(PriceUpdateDto priceUpdate);
    void onBatchRecalled(RecallDto recall);
}
