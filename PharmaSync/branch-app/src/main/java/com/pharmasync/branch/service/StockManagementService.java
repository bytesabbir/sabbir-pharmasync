package com.pharmasync.branch.service;

import com.pharmasync.branch.entity.*;
import com.pharmasync.branch.repository.*;
import com.pharmasync.shared.dto.ReorderSuggestionDto;
import com.pharmasync.shared.dto.StockAdjustmentPayload;
import com.pharmasync.shared.dto.StockReceivePayload;
import com.pharmasync.shared.enums.BatchStatus;
import com.pharmasync.shared.enums.OperationType;
import com.pharmasync.shared.rules.InventoryReconciliationFormula;
import com.pharmasync.shared.rules.ReorderCalculator;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;

@Service
public class StockManagementService {

    private final MedicineRepository medicineRepository;
    private final BatchRepository batchRepository;
    private final StockMovementRepository stockMovementRepository;
    private final StockCountRepository stockCountRepository;
    private final SaleRepository saleRepository;
    private final OutboxRecorderService outboxRecorderService;
    private final String branchId;

    public StockManagementService(
            MedicineRepository medicineRepository,
            BatchRepository batchRepository,
            StockMovementRepository stockMovementRepository,
            StockCountRepository stockCountRepository,
            SaleRepository saleRepository,
            OutboxRecorderService outboxRecorderService,
            @Value("${pharmasync.branch.id}") String branchId) {
        this.medicineRepository = medicineRepository;
        this.batchRepository = batchRepository;
        this.stockMovementRepository = stockMovementRepository;
        this.stockCountRepository = stockCountRepository;
        this.saleRepository = saleRepository;
        this.outboxRecorderService = outboxRecorderService;
        this.branchId = branchId;
    }

    @Transactional
    public BatchEntity receiveStock(
            String medicineId,
            String batchNumber,
            LocalDate expiryDate,
            int quantityUnits,
            BigDecimal purchasePrice,
            BigDecimal sellingPrice) {

        if (quantityUnits <= 0) {
            throw new IllegalArgumentException("Received quantity must be positive.");
        }
        MedicineEntity med = medicineRepository.findById(medicineId)
                .orElseThrow(() -> new IllegalArgumentException("Medicine not found: " + medicineId));

        BatchEntity batch = batchRepository.findByBranchIdAndBatchNumber(branchId, batchNumber)
                .orElseGet(() -> {
                    BatchEntity b = new BatchEntity();
                    b.setBranchId(branchId);
                    b.setMedicineId(med.getMedicineId());
                    b.setBatchNumber(batchNumber);
                    b.setExpiryDate(expiryDate);
                    b.setQuantityUnits(0);
                    b.setPurchasePrice(purchasePrice);
                    b.setSellingPrice(sellingPrice != null ? sellingPrice : med.getBaseTabletPrice());
                    b.setStatus(expiryDate.isBefore(LocalDate.now()) ? BatchStatus.EXPIRED : BatchStatus.ACTIVE);
                    return b;
                });

        batch.setQuantityUnits(batch.getQuantityUnits() + quantityUnits);
        batch.setPurchasePrice(purchasePrice);
        if (sellingPrice != null) {
            batch.setSellingPrice(sellingPrice);
        }
        BatchEntity saved = batchRepository.save(batch);

        Instant now = Instant.now();
        StockMovementEntity movement = new StockMovementEntity();
        movement.setBranchId(branchId);
        movement.setMedicineId(medicineId);
        movement.setBatchNumber(batchNumber);
        movement.setMovementType("RECEIPT");
        movement.setSignedDeltaUnits(quantityUnits);
        movement.setReferenceId("GRN-" + batchNumber);
        movement.setOccurredAt(now);
        stockMovementRepository.save(movement);

        StockReceivePayload payload = new StockReceivePayload(
                branchId, medicineId, batchNumber, expiryDate.toString(), quantityUnits,
                purchasePrice.toPlainString(), saved.getSellingPrice().toPlainString(), now);
        outboxRecorderService.recordOperation(OperationType.STOCK_RECEIVED, payload, now);

        return saved;
    }

    @Transactional
    public StockCountEntity recordStockCount(String batchNumber, int physicalQuantityUnits, String reason, String countedBy) {
        if (physicalQuantityUnits < 0) {
            throw new IllegalArgumentException("Physical count cannot be negative.");
        }
        BatchEntity batch = batchRepository.findByBranchIdAndBatchNumber(branchId, batchNumber)
                .orElseThrow(() -> new IllegalArgumentException("Batch not found: " + batchNumber));

        int systemQty = batch.getQuantityUnits();
        int variance = physicalQuantityUnits - systemQty;

        batch.setQuantityUnits(physicalQuantityUnits);
        batchRepository.save(batch);

        Instant now = Instant.now();
        StockCountEntity count = new StockCountEntity();
        count.setBranchId(branchId);
        count.setMedicineId(batch.getMedicineId());
        count.setBatchNumber(batchNumber);
        count.setSystemQuantityUnits(systemQty);
        count.setPhysicalQuantityUnits(physicalQuantityUnits);
        count.setVarianceUnits(variance);
        count.setReason(reason != null && !reason.isBlank() ? reason : "Routine physical stock count");
        count.setCountedBy(countedBy != null ? countedBy : "pharmacist");
        count.setCountedAt(now);
        StockCountEntity saved = stockCountRepository.save(count);

        if (variance != 0) {
            StockMovementEntity movement = new StockMovementEntity();
            movement.setBranchId(branchId);
            movement.setMedicineId(batch.getMedicineId());
            movement.setBatchNumber(batchNumber);
            movement.setMovementType("ADJUSTMENT");
            movement.setSignedDeltaUnits(variance);
            movement.setReferenceId("CNT-" + saved.getId());
            movement.setOccurredAt(now);
            stockMovementRepository.save(movement);

            StockAdjustmentPayload payload = new StockAdjustmentPayload(
                    branchId, batch.getMedicineId(), batchNumber, variance,
                    count.getReason(), count.getCountedBy(), now);
            outboxRecorderService.recordOperation(OperationType.STOCK_ADJUSTED, payload, now);
        }

        return saved;
    }

    public List<BatchEntity> findBatchesExpiringWithin90Days(LocalDate today) {
        return batchRepository.findByBranchIdAndExpiryDateBetweenOrderByExpiryDateAsc(
                branchId, today, today.plusDays(90));
    }

    public List<ReorderSuggestionDto> generateReorderSuggestions() {
        Instant thirtyDaysAgo = Instant.now().minus(30, ChronoUnit.DAYS);
        List<SaleEntity> recentSales = saleRepository.findBySoldAtAfter(thirtyDaysAgo);

        List<MedicineEntity> medicines = medicineRepository.findAll();
        List<BatchEntity> allBatches = batchRepository.findByBranchIdOrderByExpiryDateAsc(branchId);
        LocalDate today = LocalDate.now();

        List<ReorderSuggestionDto> suggestions = new ArrayList<>();
        for (MedicineEntity med : medicines) {
            int sold30Days = recentSales.stream()
                    .flatMap(s -> s.getItems().stream())
                    .filter(i -> i.getMedicineId().equals(med.getMedicineId()))
                    .mapToInt(SaleItemEntity::getBaseUnitsDeducted)
                    .sum();

            int available = allBatches.stream()
                    .filter(b -> b.getMedicineId().equals(med.getMedicineId())
                            && b.getStatus() == BatchStatus.ACTIVE
                            && !b.getExpiryDate().isBefore(today))
                    .mapToInt(BatchEntity::getQuantityUnits)
                    .sum();

            suggestions.add(ReorderCalculator.calculate(
                    branchId,
                    med.getMedicineId(),
                    med.getBrandName() + " " + med.getStrength(),
                    sold30Days,
                    med.getSupplierLeadTimeDays(),
                    med.getSafetyStockUnits(),
                    available
            ));
        }
        return suggestions;
    }

    public boolean verifyBatchReconciliation(String medicineId, String batchNumber) {
        BatchEntity batch = batchRepository.findByBranchIdAndBatchNumber(branchId, batchNumber)
                .orElseThrow(() -> new IllegalArgumentException("Batch not found: " + batchNumber));
        List<StockMovementEntity> moves = stockMovementRepository
                .findByBranchIdAndMedicineIdAndBatchNumber(branchId, medicineId, batchNumber);

        int receipts = 0, sales = 0, returns = 0, transfersIn = 0, transfersOut = 0, adjustments = 0;
        for (StockMovementEntity m : moves) {
            switch (m.getMovementType()) {
                case "RECEIPT" -> receipts += m.getSignedDeltaUnits();
                case "SALE" -> sales += Math.abs(m.getSignedDeltaUnits());
                case "RETURN" -> returns += m.getSignedDeltaUnits();
                case "TRANSFER_IN" -> transfersIn += m.getSignedDeltaUnits();
                case "TRANSFER_OUT" -> transfersOut += Math.abs(m.getSignedDeltaUnits());
                case "ADJUSTMENT" -> adjustments += m.getSignedDeltaUnits();
                default -> { }
            }
        }
        return InventoryReconciliationFormula.isReconciled(
                batch.getQuantityUnits(), receipts, sales, returns, transfersIn, transfersOut, adjustments);
    }
}
