package com.pharmasync.branch.service;

import com.pharmasync.branch.entity.*;
import com.pharmasync.branch.pattern.adapter.ReceiptPrinterAdapter;
import com.pharmasync.branch.pattern.state.BatchStateFactory;
import com.pharmasync.branch.pattern.strategy.BatchPickingStrategy;
import com.pharmasync.branch.pattern.strategy.PickedBatchSlice;
import com.pharmasync.branch.repository.BatchRepository;
import com.pharmasync.branch.repository.MedicineRepository;
import com.pharmasync.branch.repository.SaleRepository;
import com.pharmasync.branch.repository.StockMovementRepository;
import com.pharmasync.shared.dto.PrescriptionDto;
import com.pharmasync.shared.dto.SaleItemDto;
import com.pharmasync.shared.dto.SaleRequestDto;
import com.pharmasync.shared.enums.OperationType;
import com.pharmasync.shared.enums.UnitLevel;
import com.pharmasync.shared.pack.UnitConverter;
import com.pharmasync.shared.rules.PrescriptionValidator;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Unit of Work service for offline-first POS checkout.
 * Executes FEFO allocation, prescription validation, batch deduction, stock movement,
 * local sale persistence, outbox logging, and receipt printing inside one ACID transaction.
 */
@Service
public class PosCheckoutService {

    private final MedicineRepository medicineRepository;
    private final BatchRepository batchRepository;
    private final SaleRepository saleRepository;
    private final StockMovementRepository stockMovementRepository;
    private final BatchPickingStrategy batchPickingStrategy;
    private final OutboxRecorderService outboxRecorderService;
    private final ReceiptPrinterAdapter receiptPrinterAdapter;
    private final String branchId;

    public PosCheckoutService(
            MedicineRepository medicineRepository,
            BatchRepository batchRepository,
            SaleRepository saleRepository,
            StockMovementRepository stockMovementRepository,
            BatchPickingStrategy batchPickingStrategy,
            OutboxRecorderService outboxRecorderService,
            ReceiptPrinterAdapter receiptPrinterAdapter,
            @Value("${pharmasync.branch.id}") String branchId) {
        this.medicineRepository = medicineRepository;
        this.batchRepository = batchRepository;
        this.saleRepository = saleRepository;
        this.stockMovementRepository = stockMovementRepository;
        this.batchPickingStrategy = batchPickingStrategy;
        this.outboxRecorderService = outboxRecorderService;
        this.receiptPrinterAdapter = receiptPrinterAdapter;
        this.branchId = branchId;
    }

    public record CheckoutResult(SaleEntity sale, String printedReceipt) {}

    public record CartLineRequest(String medicineId, UnitLevel unitLevel, int quantity) {}

    @Transactional
    public CheckoutResult processSale(
            List<CartLineRequest> cartLines,
            PrescriptionDto prescription,
            String cashierUsername,
            LocalDate businessDate,
            Instant soldAt) {

        if (cartLines == null || cartLines.isEmpty()) {
            throw new IllegalArgumentException("Cart cannot be empty.");
        }

        LocalDate today = businessDate != null ? businessDate : LocalDate.now();
        Instant timestamp = soldAt != null ? soldAt : Instant.now();

        UUID saleId = UUID.randomUUID();
        String receiptNumber = branchId + "-" + timestamp.toEpochMilli() + "-" + saleId.toString().substring(0, 6).toUpperCase();

        SaleEntity sale = new SaleEntity();
        sale.setSaleId(saleId);
        sale.setReceiptNumber(receiptNumber);
        sale.setBranchId(branchId);
        sale.setCashierUsername(cashierUsername != null ? cashierUsername : "pharmacist");
        sale.setSoldAt(timestamp);

        boolean anyPrescriptionRequired = false;
        BigDecimal grandTotal = BigDecimal.ZERO;
        List<SaleItemDto> outboxItems = new ArrayList<>();

        for (CartLineRequest line : cartLines) {
            MedicineEntity med = medicineRepository.findById(line.medicineId())
                    .orElseThrow(() -> new IllegalArgumentException("Unknown medicine: " + line.medicineId()));

            if (med.isPrescriptionOnly()) {
                anyPrescriptionRequired = true;
            }

            int baseUnitsNeeded = UnitConverter.toBaseTablets(
                    line.quantity(), line.unitLevel(), med.getStripsPerBox(), med.getTabletsPerStrip());

            List<BatchEntity> candidateBatches = batchRepository
                    .findByBranchIdAndMedicineIdOrderByExpiryDateAsc(branchId, med.getMedicineId());

            List<PickedBatchSlice> slices = batchPickingStrategy.pickBatches(candidateBatches, baseUnitsNeeded, today);

            for (PickedBatchSlice slice : slices) {
                BatchEntity batch = slice.batch();
                int unitsToDeduct = slice.unitsPicked();

                BatchStateFactory.from(batch).deductStock(batch, unitsToDeduct, today);
                batchRepository.save(batch);

                BigDecimal lineTotal = batch.getSellingPrice().multiply(BigDecimal.valueOf(unitsToDeduct));
                grandTotal = grandTotal.add(lineTotal);

                SaleItemEntity itemEntity = new SaleItemEntity();
                itemEntity.setSale(sale);
                itemEntity.setMedicineId(med.getMedicineId());
                itemEntity.setBatchNumber(batch.getBatchNumber());
                itemEntity.setUnitLevel(line.unitLevel());
                itemEntity.setRequestedQuantity(line.quantity());
                itemEntity.setBaseUnitsDeducted(unitsToDeduct);
                itemEntity.setUnitPrice(batch.getSellingPrice());
                itemEntity.setLineTotal(lineTotal);
                sale.getItems().add(itemEntity);

                StockMovementEntity movement = new StockMovementEntity();
                movement.setBranchId(branchId);
                movement.setMedicineId(med.getMedicineId());
                movement.setBatchNumber(batch.getBatchNumber());
                movement.setMovementType("SALE");
                movement.setSignedDeltaUnits(-unitsToDeduct);
                movement.setReferenceId(receiptNumber);
                movement.setOccurredAt(timestamp);
                stockMovementRepository.save(movement);

                outboxItems.add(new SaleItemDto(
                        med.getMedicineId(),
                        batch.getBatchNumber(),
                        line.unitLevel(),
                        line.quantity(),
                        unitsToDeduct,
                        batch.getSellingPrice(),
                        lineTotal
                ));
            }
        }

        // FR8 & QA4: Enforce prescription validation before committing sale
        PrescriptionValidator.validateIfRequired(anyPrescriptionRequired, prescription);
        if (prescription != null && prescription.prescriberRegNo() != null && !prescription.prescriberRegNo().isBlank()) {
            PrescriptionEntity rxEntity = new PrescriptionEntity();
            rxEntity.setSale(sale);
            rxEntity.setPrescriberRegNo(prescription.prescriberRegNo().trim());
            rxEntity.setPatientName(prescription.patientName().trim());
            rxEntity.setPrescriptionDate(prescription.prescriptionDate());
            sale.setPrescription(rxEntity);
        }

        sale.setTotalAmount(grandTotal);
        SaleEntity savedSale = saleRepository.save(sale);

        SaleRequestDto payload = new SaleRequestDto(
                savedSale.getSaleId(),
                savedSale.getReceiptNumber(),
                branchId,
                savedSale.getCashierUsername(),
                savedSale.getSoldAt(),
                outboxItems,
                prescription,
                grandTotal
        );
        outboxRecorderService.recordOperation(OperationType.SALE_CREATED, payload, timestamp);

        String receiptText = receiptPrinterAdapter.formatAndPrintReceipt(savedSale);
        return new CheckoutResult(savedSale, receiptText);
    }
}
