package com.pharmasync.branch.pattern.observer;

import com.pharmasync.branch.entity.BatchEntity;
import com.pharmasync.branch.entity.MedicineEntity;
import com.pharmasync.branch.entity.RecallNoticeEntity;
import com.pharmasync.branch.pattern.state.BatchStateFactory;
import com.pharmasync.branch.repository.BatchRepository;
import com.pharmasync.branch.repository.MedicineRepository;
import com.pharmasync.branch.repository.RecallNoticeRepository;
import com.pharmasync.shared.dto.PriceUpdateDto;
import com.pharmasync.shared.dto.RecallDto;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;

/**
 * Concrete Observer updating local branch catalogue prices and blocking recalled batches.
 */
@Component
public class LocalInventoryObserver implements BranchCatalogueObserver {

    private final MedicineRepository medicineRepository;
    private final BatchRepository batchRepository;
    private final RecallNoticeRepository recallNoticeRepository;
    private final String branchId;

    public LocalInventoryObserver(
            MedicineRepository medicineRepository,
            BatchRepository batchRepository,
            RecallNoticeRepository recallNoticeRepository,
            @Value("${pharmasync.branch.id}") String branchId) {
        this.medicineRepository = medicineRepository;
        this.batchRepository = batchRepository;
        this.recallNoticeRepository = recallNoticeRepository;
        this.branchId = branchId;
    }

    @Override
    @Transactional
    public void onPriceUpdated(PriceUpdateDto priceUpdate) {
        medicineRepository.findById(priceUpdate.medicineId()).ifPresent(med -> {
            med.setBaseTabletPrice(priceUpdate.newTabletPrice());
            med.setUpdatedAt(Instant.now());
            medicineRepository.save(med);
        });
        List<BatchEntity> batches = batchRepository.findByBranchIdAndMedicineIdOrderByExpiryDateAsc(
                branchId, priceUpdate.medicineId());
        for (BatchEntity batch : batches) {
            batch.setSellingPrice(priceUpdate.newTabletPrice());
            batchRepository.save(batch);
        }
    }

    @Override
    @Transactional
    public void onBatchRecalled(RecallDto recall) {
        if (!recallNoticeRepository.existsById(recall.recallId())) {
            RecallNoticeEntity notice = new RecallNoticeEntity();
            notice.setRecallId(recall.recallId());
            notice.setBatchNumber(recall.batchNumber());
            notice.setMedicineId(recall.medicineId());
            notice.setReason(recall.reason());
            notice.setRecalledAt(recall.recalledAt());
            notice.setReceivedAtBranchAt(Instant.now());
            notice.setIssuedBy(recall.issuedBy());
            recallNoticeRepository.save(notice);
        }
        batchRepository.findByBranchIdAndBatchNumber(branchId, recall.batchNumber()).ifPresent(batch -> {
            BatchStateFactory.from(batch).recall(batch);
            batchRepository.save(batch);
        });
    }
}
