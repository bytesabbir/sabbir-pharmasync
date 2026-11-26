package com.pharmasync.headoffice.service;

import com.pharmasync.headoffice.entity.*;
import com.pharmasync.headoffice.repository.*;
import com.pharmasync.shared.dto.ReorderSuggestionDto;
import com.pharmasync.shared.enums.BatchStatus;
import com.pharmasync.shared.rules.InventoryReconciliationFormula;
import com.pharmasync.shared.rules.ReorderCalculator;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Service
public class CentralAnalyticsService {

    private final BranchRepository branchRepository;
    private final CentralMedicineRepository medicineRepository;
    private final CentralBatchRepository batchRepository;
    private final CentralSaleRepository saleRepository;
    private final CentralStockMovementRepository movementRepository;

    public CentralAnalyticsService(
            BranchRepository branchRepository,
            CentralMedicineRepository medicineRepository,
            CentralBatchRepository batchRepository,
            CentralSaleRepository saleRepository,
            CentralStockMovementRepository movementRepository) {
        this.branchRepository = branchRepository;
        this.medicineRepository = medicineRepository;
        this.batchRepository = batchRepository;
        this.saleRepository = saleRepository;
        this.movementRepository = movementRepository;
    }

    public BigDecimal calculateTotalStockValue() {
        return batchRepository.findAll().stream()
                .filter(b -> b.getStatus() == BatchStatus.ACTIVE && b.getQuantityUnits() > 0)
                .map(b -> b.getSellingPrice().multiply(BigDecimal.valueOf(b.getQuantityUnits())))
                .reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    public Map<String, Integer> stockByProduct() {
        return batchRepository.findAll().stream()
                .collect(Collectors.groupingBy(
                        CentralBatchEntity::getMedicineId,
                        Collectors.summingInt(CentralBatchEntity::getQuantityUnits)
                ));
    }

    public Map<String, Integer> stockByBranch() {
        return batchRepository.findAll().stream()
                .collect(Collectors.groupingBy(
                        CentralBatchEntity::getBranchId,
                        Collectors.summingInt(CentralBatchEntity::getQuantityUnits)
                ));
    }

    public List<CentralBatchEntity> batchesExpiringWithin90Days() {
        LocalDate today = LocalDate.now();
        return batchRepository.findByExpiryDateBetweenOrderByExpiryDateAsc(today, today.plusDays(90));
    }

    public List<ReorderSuggestionDto> generateChainReorderSuggestions() {
        Instant thirtyDaysAgo = Instant.now().minus(30, ChronoUnit.DAYS);
        List<CentralSaleEntity> recentSales = saleRepository.findBySoldAtAfter(thirtyDaysAgo);
        List<BranchEntity> branches = branchRepository.findAll();
        List<CentralMedicineEntity> medicines = medicineRepository.findAll();
        List<CentralBatchEntity> batches = batchRepository.findAll();
        LocalDate today = LocalDate.now();

        List<ReorderSuggestionDto> list = new ArrayList<>();
        for (BranchEntity br : branches) {
            for (CentralMedicineEntity med : medicines) {
                int sold30 = recentSales.stream()
                        .filter(s -> s.getBranchId().equals(br.getBranchId()))
                        .flatMap(s -> s.getItems().stream())
                        .filter(i -> i.getMedicineId().equals(med.getMedicineId()))
                        .mapToInt(CentralSaleItemEntity::getBaseUnitsDeducted)
                        .sum();

                int avail = batches.stream()
                        .filter(b -> b.getBranchId().equals(br.getBranchId())
                                && b.getMedicineId().equals(med.getMedicineId())
                                && b.getStatus() == BatchStatus.ACTIVE
                                && !b.getExpiryDate().isBefore(today))
                        .mapToInt(CentralBatchEntity::getQuantityUnits)
                        .sum();

                list.add(ReorderCalculator.calculate(
                        br.getBranchId(),
                        med.getMedicineId(),
                        med.getBrandName() + " " + med.getStrength(),
                        sold30,
                        med.getSupplierLeadTimeDays(),
                        med.getSafetyStockUnits(),
                        avail
                ));
            }
        }
        return list;
    }

    public boolean verifyBatchReconciliation(String branchId, String medicineId, String batchNumber) {
        CentralBatchEntity batch = batchRepository.findByBranchIdAndBatchNumber(branchId, batchNumber)
                .orElseThrow(() -> new IllegalArgumentException("Batch not found centrally"));
        List<CentralStockMovementEntity> moves = movementRepository
                .findByBranchIdAndMedicineIdAndBatchNumber(branchId, medicineId, batchNumber);

        int receipts = 0, sales = 0, returns = 0, tIn = 0, tOut = 0, adj = 0;
        for (CentralStockMovementEntity m : moves) {
            switch (m.getMovementType()) {
                case "RECEIPT" -> receipts += m.getSignedDeltaUnits();
                case "SALE" -> sales += Math.abs(m.getSignedDeltaUnits());
                case "RETURN" -> returns += m.getSignedDeltaUnits();
                case "TRANSFER_IN" -> tIn += m.getSignedDeltaUnits();
                case "TRANSFER_OUT" -> tOut += Math.abs(m.getSignedDeltaUnits());
                case "ADJUSTMENT" -> adj += m.getSignedDeltaUnits();
                default -> { }
            }
        }
        return InventoryReconciliationFormula.isReconciled(
                batch.getQuantityUnits(), receipts, sales, returns, tIn, tOut, adj);
    }
}
