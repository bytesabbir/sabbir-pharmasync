package com.pharmasync.headoffice.service;

import com.pharmasync.headoffice.entity.*;
import com.pharmasync.headoffice.repository.*;
import com.pharmasync.shared.enums.BatchStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.*;

/**
 * FR7: Central Batch Recall Management & Consolidated Recall Reporting.
 */
@Service
public class RecallManagementService {

    private final RecallRepository recallRepository;
    private final CentralBatchRepository batchRepository;
    private final CentralSaleRepository saleRepository;

    public RecallManagementService(
            RecallRepository recallRepository,
            CentralBatchRepository batchRepository,
            CentralSaleRepository saleRepository) {
        this.recallRepository = recallRepository;
        this.batchRepository = batchRepository;
        this.saleRepository = saleRepository;
    }

    public record ConsolidatedRecallReport(
            RecallEntity recall,
            Map<String, Integer> remainingRecalledUnitsByBranch,
            int totalSoldAfterRecallTime
    ) {}

    @Transactional
    public RecallEntity issueBatchRecall(String batchNumber, String medicineId, String reason, String issuedBy) {
        RecallEntity recall = recallRepository.findByBatchNumber(batchNumber).orElseGet(() -> {
            RecallEntity r = new RecallEntity();
            r.setRecallId("RCL-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase());
            return r;
        });
        recall.setBatchNumber(batchNumber);
        recall.setMedicineId(medicineId);
        recall.setReason(reason);
        recall.setRecalledAt(Instant.now());
        recall.setIssuedBy(issuedBy != null ? issuedBy : "admin");
        RecallEntity saved = recallRepository.save(recall);

        for (CentralBatchEntity b : batchRepository.findByBatchNumber(batchNumber)) {
            b.setStatus(BatchStatus.RECALLED);
            batchRepository.save(b);
        }
        return saved;
    }

    public List<ConsolidatedRecallReport> generateConsolidatedReports() {
        List<RecallEntity> recalls = recallRepository.findAllByOrderByRecalledAtDesc();
        List<CentralSaleEntity> allSales = saleRepository.findAll();

        List<ConsolidatedRecallReport> reports = new ArrayList<>();
        for (RecallEntity recall : recalls) {
            Map<String, Integer> byBranch = new LinkedHashMap<>();
            for (CentralBatchEntity b : batchRepository.findByBatchNumber(recall.getBatchNumber())) {
                byBranch.merge(b.getBranchId(), Math.max(0, b.getQuantityUnits()), Integer::sum);
            }
            int soldAfter = allSales.stream()
                    .filter(s -> s.getSoldAt().isAfter(recall.getRecalledAt()))
                    .flatMap(s -> s.getItems().stream())
                    .filter(i -> i.getBatchNumber().equals(recall.getBatchNumber()))
                    .mapToInt(CentralSaleItemEntity::getBaseUnitsDeducted)
                    .sum();
            reports.add(new ConsolidatedRecallReport(recall, byBranch, soldAfter));
        }
        return reports;
    }
}
