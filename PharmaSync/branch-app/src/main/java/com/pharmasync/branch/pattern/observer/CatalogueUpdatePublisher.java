package com.pharmasync.branch.pattern.observer;

import com.pharmasync.shared.dto.PriceUpdateDto;
import com.pharmasync.shared.dto.RecallDto;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * Subject in the Observer pattern that notifies registered branch listeners
 * whenever Head Office pushes price updates or batch recalls.
 */
@Component
public class CatalogueUpdatePublisher {

    private final List<BranchCatalogueObserver> observers;

    public CatalogueUpdatePublisher(List<BranchCatalogueObserver> observers) {
        this.observers = observers;
    }

    public void publishPriceUpdate(PriceUpdateDto update) {
        for (BranchCatalogueObserver observer : observers) {
            observer.onPriceUpdated(update);
        }
    }

    public void publishBatchRecall(RecallDto recall) {
        for (BranchCatalogueObserver observer : observers) {
            observer.onBatchRecalled(recall);
        }
    }
}
