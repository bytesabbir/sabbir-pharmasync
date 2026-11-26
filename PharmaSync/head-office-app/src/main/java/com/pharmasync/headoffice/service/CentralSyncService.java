package com.pharmasync.headoffice.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.pharmasync.headoffice.conflict.NegativeStockConflictStrategy;
import com.pharmasync.headoffice.conflict.OfflineRecallConflictStrategy;
import com.pharmasync.headoffice.conflict.OldPriceSaleConflictStrategy;
import com.pharmasync.headoffice.entity.*;
import com.pharmasync.headoffice.repository.*;
import com.pharmasync.shared.command.OperationEnvelope;
import com.pharmasync.shared.dto.*;
import com.pharmasync.shared.enums.BatchStatus;
import com.pharmasync.shared.enums.ConflictType;
import com.pharmasync.shared.enums.TransferStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * FR4 & FR5: Idempotent, operation-based Head Office synchronization engine.
 * Deduplicates operations by UUID in SyncAcknowledgementEntity so no operation is ever processed twice.
 */
@Service
public class CentralSyncService {

    private final SyncAcknowledgementRepository ackRepository;
    private final BranchRepository branchRepository;
    private final CentralMedicineRepository medicineRepository;
    private final RegionalPriceListRepository priceListRepository;
    private final CentralBatchRepository batchRepository;
    private final CentralSaleRepository saleRepository;
    private final CentralTransferRepository transferRepository;
    private final RecallRepository recallRepository;
    private final ConflictRecordRepository conflictRecordRepository;
    private final CentralStockMovementRepository stockMovementRepository;
    private final OldPriceSaleConflictStrategy oldPriceStrategy;
    private final NegativeStockConflictStrategy negativeStockStrategy;
    private final OfflineRecallConflictStrategy offlineRecallStrategy;
    private final ObjectMapper objectMapper;

    public CentralSyncService(
            SyncAcknowledgementRepository ackRepository,
            BranchRepository branchRepository,
            CentralMedicineRepository medicineRepository,
            RegionalPriceListRepository priceListRepository,
            CentralBatchRepository batchRepository,
            CentralSaleRepository saleRepository,
            CentralTransferRepository transferRepository,
            RecallRepository recallRepository,
            ConflictRecordRepository conflictRecordRepository,
            CentralStockMovementRepository stockMovementRepository,
            OldPriceSaleConflictStrategy oldPriceStrategy,
            NegativeStockConflictStrategy negativeStockStrategy,
            OfflineRecallConflictStrategy offlineRecallStrategy,
            ObjectMapper objectMapper) {
        this.ackRepository = ackRepository;
        this.branchRepository = branchRepository;
        this.medicineRepository = medicineRepository;
        this.priceListRepository = priceListRepository;
        this.batchRepository = batchRepository;
        this.saleRepository = saleRepository;
        this.transferRepository = transferRepository;
        this.recallRepository = recallRepository;
        this.conflictRecordRepository = conflictRecordRepository;
        this.stockMovementRepository = stockMovementRepository;
        this.oldPriceStrategy = oldPriceStrategy;
        this.negativeStockStrategy = negativeStockStrategy;
        this.offlineRecallStrategy = offlineRecallStrategy;
        this.objectMapper = objectMapper;
    }

    @Transactional
    public SyncBatchResponse processSyncBatch(SyncBatchRequest request) {
        List<UUID> acked = new ArrayList<>();
        List<UUID> duplicates = new ArrayList<>();
        List<ConflictReportDto> detectedConflicts = new ArrayList<>();

        BranchEntity branch = branchRepository.findById(request.branchId())
                .orElseThrow(() -> new IllegalArgumentException("Unknown branch: " + request.branchId()));

        long highestSeq = branch.getLastAckSequence();

        for (OperationEnvelope op : request.operations()) {
            if (ackRepository.existsById(op.getOperationId())) {
                duplicates.add(op.getOperationId());
                if (op.getSequenceNumber() > highestSeq) {
                    highestSeq = op.getSequenceNumber();
                }
                continue;
            }

            List<ConflictRecordEntity> opConflicts = applyOperation(op);
            for (ConflictRecordEntity c : opConflicts) {
                detectedConflicts.add(toDto(c));
            }

            SyncAcknowledgementEntity ack = new SyncAcknowledgementEntity();
            ack.setOperationId(op.getOperationId());
            ack.setBranchId(op.getBranchId());
            ack.setOperationType(op.getOperationType());
            ack.setSequenceNumber(op.getSequenceNumber());
            ack.setPayloadJson(op.getPayloadJson());
            ack.setOccurredAt(op.getOccurredAt());
            ack.setAcknowledgedAt(Instant.now());
            ackRepository.save(ack);

            acked.add(op.getOperationId());
            if (op.getSequenceNumber() > highestSeq) {
                highestSeq = op.getSequenceNumber();
            }
        }

        branch.setLastSyncAt(Instant.now());
        branch.setLastAckSequence(highestSeq);
        branchRepository.save(branch);

        return new SyncBatchResponse(
                request.branchId(),
                request.batchSyncId(),
                acked,
                duplicates,
                highestSeq,
                detectedConflicts,
                Instant.now()
        );
    }

    private List<ConflictRecordEntity> applyOperation(OperationEnvelope op) {
        List<ConflictRecordEntity> conflicts = new ArrayList<>();
        try {
            switch (op.getOperationType()) {
                case SALE_CREATED -> {
                    SaleRequestDto dto = objectMapper.readValue(op.getPayloadJson(), SaleRequestDto.class);
                    conflicts.addAll(applySaleCreated(dto));
                }
                case SALE_RETURNED -> {
                    ReturnRequestDto dto = objectMapper.readValue(op.getPayloadJson(), ReturnRequestDto.class);
                    applySaleReturned(dto);
                }
                case STOCK_RECEIVED -> {
                    StockReceivePayload dto = objectMapper.readValue(op.getPayloadJson(), StockReceivePayload.class);
                    applyStockReceived(dto);
                }
                case STOCK_ADJUSTED -> {
                    StockAdjustmentPayload dto = objectMapper.readValue(op.getPayloadJson(), StockAdjustmentPayload.class);
                    conflicts.addAll(applyStockAdjusted(dto));
                }
                case STOCK_TRANSFERRED -> {
                    StockTransferDto dto = objectMapper.readValue(op.getPayloadJson(), StockTransferDto.class);
                    conflicts.addAll(applyStockTransferred(dto));
                }
                default -> { }
            }
        } catch (JsonProcessingException e) {
            throw new IllegalArgumentException("Invalid payload JSON for operation " + op.getOperationId(), e);
        }
        return conflicts;
    }

    private List<ConflictRecordEntity> applySaleCreated(SaleRequestDto dto) {
        List<ConflictRecordEntity> conflicts = new ArrayList<>();
        if (saleRepository.existsById(dto.saleId())) {
            return conflicts;
        }

        CentralSaleEntity sale = new CentralSaleEntity();
        sale.setSaleId(dto.saleId());
        sale.setReceiptNumber(dto.receiptNumber());
        sale.setBranchId(dto.branchId());
        sale.setCashierUsername(dto.cashierUsername());
        sale.setSoldAt(dto.soldAt());
        sale.setTotalAmount(dto.totalAmount());

        if (dto.prescription() != null) {
            CentralPrescriptionEntity rx = new CentralPrescriptionEntity();
            rx.setSale(sale);
            rx.setBranchId(dto.branchId());
            rx.setPrescriberRegNo(dto.prescription().prescriberRegNo());
            rx.setPatientName(dto.prescription().patientName());
            rx.setPrescriptionDate(dto.prescription().prescriptionDate());
            sale.setPrescription(rx);
        }

        for (SaleItemDto itemDto : dto.items()) {
            CentralSaleItemEntity item = new CentralSaleItemEntity();
            item.setSale(sale);
            item.setMedicineId(itemDto.medicineId());
            item.setBatchNumber(itemDto.batchNumber());
            item.setUnitLevel(itemDto.unitLevel());
            item.setRequestedQuantity(itemDto.requestedQuantity());
            item.setBaseUnitsDeducted(itemDto.baseUnitsDeducted());
            item.setUnitPrice(itemDto.unitPrice());
            item.setLineTotal(itemDto.lineTotal());
            sale.getItems().add(item);

            CentralBatchEntity batch = findOrCreateBatch(dto.branchId(), itemDto.medicineId(), itemDto.batchNumber(), itemDto.unitPrice());
            batch.setQuantityUnits(batch.getQuantityUnits() - itemDto.baseUnitsDeducted());
            batchRepository.save(batch);

            recordMovement(dto.branchId(), itemDto.medicineId(), itemDto.batchNumber(), "SALE", -itemDto.baseUnitsDeducted(), dto.receiptNumber(), dto.soldAt());

            // Evaluate deterministic conflict strategies (FR5)
            var ctx = new OldPriceSaleConflictStrategy.SaleItemContext(dto, itemDto);
            oldPriceStrategy.evaluateAndResolve(ctx).ifPresent(conflicts::add);
            offlineRecallStrategy.evaluateAndResolve(ctx).ifPresent(conflicts::add);
            negativeStockStrategy.evaluateAndResolve(batch).ifPresent(conflicts::add);
        }

        saleRepository.save(sale);
        return conflicts;
    }

    private void applySaleReturned(ReturnRequestDto dto) {
        CentralBatchEntity batch = findOrCreateBatch(dto.branchId(), dto.medicineId(), dto.batchNumber(), BigDecimal.ONE);
        batch.setQuantityUnits(batch.getQuantityUnits() + dto.returnedBaseUnits());
        batchRepository.save(batch);

        recordMovement(dto.branchId(), dto.medicineId(), dto.batchNumber(), "RETURN", dto.returnedBaseUnits(), dto.receiptNumber(), dto.returnedAt());
    }

    private void applyStockReceived(StockReceivePayload dto) {
        CentralBatchEntity batch = batchRepository.findByBranchIdAndBatchNumber(dto.branchId(), dto.batchNumber())
                .orElseGet(() -> {
                    CentralBatchEntity b = new CentralBatchEntity();
                    b.setBranchId(dto.branchId());
                    b.setMedicineId(dto.medicineId());
                    b.setBatchNumber(dto.batchNumber());
                    b.setExpiryDate(LocalDate.parse(dto.expiryDateIso()));
                    b.setQuantityUnits(0);
                    b.setPurchasePrice(new BigDecimal(dto.purchasePrice()));
                    b.setSellingPrice(new BigDecimal(dto.sellingPrice()));
                    b.setStatus(BatchStatus.ACTIVE);
                    return b;
                });
        batch.setQuantityUnits(batch.getQuantityUnits() + dto.quantityUnits());
        batchRepository.save(batch);

        recordMovement(dto.branchId(), dto.medicineId(), dto.batchNumber(), "RECEIPT", dto.quantityUnits(), "GRN-" + dto.batchNumber(), dto.receivedAt());
    }

    private List<ConflictRecordEntity> applyStockAdjusted(StockAdjustmentPayload dto) {
        List<ConflictRecordEntity> conflicts = new ArrayList<>();
        CentralBatchEntity batch = findOrCreateBatch(dto.branchId(), dto.medicineId(), dto.batchNumber(), BigDecimal.ONE);
        batch.setQuantityUnits(batch.getQuantityUnits() + dto.deltaUnits());
        batchRepository.save(batch);

        recordMovement(dto.branchId(), dto.medicineId(), dto.batchNumber(), "ADJUSTMENT", dto.deltaUnits(), dto.reason(), dto.adjustedAt());
        negativeStockStrategy.evaluateAndResolve(batch).ifPresent(conflicts::add);
        return conflicts;
    }

    private List<ConflictRecordEntity> applyStockTransferred(StockTransferDto dto) {
        List<ConflictRecordEntity> conflicts = new ArrayList<>();
        CentralTransferEntity transfer = transferRepository.findById(dto.transferId()).orElseGet(CentralTransferEntity::new);
        TransferStatus previousStatus = transfer.getStatus();

        transfer.setTransferId(dto.transferId());
        transfer.setSourceBranchId(dto.sourceBranchId());
        transfer.setDestinationBranchId(dto.destinationBranchId());
        transfer.setMedicineId(dto.medicineId());
        transfer.setBatchNumber(dto.batchNumber());
        transfer.setDispatchedQuantityUnits(dto.dispatchedQuantityUnits());
        transfer.setReceivedQuantityUnits(dto.receivedQuantityUnits());
        transfer.setStatus(dto.status());
        transfer.setDispatchedAt(dto.dispatchedAt());
        transfer.setReceivedAt(dto.receivedAt());
        transfer.setDiscrepancyNote(dto.discrepancyNote());
        transferRepository.save(transfer);

        if (dto.status() == TransferStatus.DISPATCHED && previousStatus == null) {
            CentralBatchEntity src = findOrCreateBatch(dto.sourceBranchId(), dto.medicineId(), dto.batchNumber(), BigDecimal.ONE);
            src.setQuantityUnits(src.getQuantityUnits() - dto.dispatchedQuantityUnits());
            batchRepository.save(src);
            recordMovement(dto.sourceBranchId(), dto.medicineId(), dto.batchNumber(), "TRANSFER_OUT", -dto.dispatchedQuantityUnits(), dto.transferId().toString(), dto.dispatchedAt());
            negativeStockStrategy.evaluateAndResolve(src).ifPresent(conflicts::add);
        } else if (dto.status() == TransferStatus.RECEIVED && previousStatus != TransferStatus.RECEIVED) {
            int rcvQty = dto.receivedQuantityUnits() != null ? dto.receivedQuantityUnits() : dto.dispatchedQuantityUnits();
            CentralBatchEntity dest = findOrCreateBatch(dto.destinationBranchId(), dto.medicineId(), dto.batchNumber(), BigDecimal.ONE);
            dest.setQuantityUnits(dest.getQuantityUnits() + rcvQty);
            batchRepository.save(dest);
            recordMovement(dto.destinationBranchId(), dto.medicineId(), dto.batchNumber(), "TRANSFER_IN", rcvQty, dto.transferId().toString(), dto.receivedAt());

            if (rcvQty != dto.dispatchedQuantityUnits()) {
                ConflictRecordEntity rec = new ConflictRecordEntity();
                rec.setConflictId(UUID.randomUUID());
                rec.setBranchId(dto.destinationBranchId());
                rec.setConflictType(ConflictType.TRANSFER_DISCREPANCY);
                rec.setMedicineId(dto.medicineId());
                rec.setBatchNumber(dto.batchNumber());
                rec.setReferenceReceipt(dto.transferId().toString());
                rec.setAffectedUnits(Math.abs(dto.dispatchedQuantityUnits() - rcvQty));
                rec.setFinancialDifference(BigDecimal.ZERO);
                rec.setDescription("Transfer discrepancy: dispatched " + dto.dispatchedQuantityUnits() + ", received " + rcvQty);
                rec.setDetectedAt(Instant.now());
                conflicts.add(conflictRecordRepository.save(rec));
            }
        }
        return conflicts;
    }

    private CentralBatchEntity findOrCreateBatch(String branchId, String medicineId, String batchNumber, BigDecimal price) {
        return batchRepository.findByBranchIdAndBatchNumber(branchId, batchNumber).orElseGet(() -> {
            CentralBatchEntity b = new CentralBatchEntity();
            b.setBranchId(branchId);
            b.setMedicineId(medicineId);
            b.setBatchNumber(batchNumber);
            b.setExpiryDate(LocalDate.now().plusMonths(12));
            b.setQuantityUnits(0);
            b.setPurchasePrice(price != null ? price : BigDecimal.ONE);
            b.setSellingPrice(price != null ? price : BigDecimal.ONE);
            b.setStatus(BatchStatus.ACTIVE);
            return batchRepository.save(b);
        });
    }

    private void recordMovement(String branchId, String medicineId, String batchNumber, String type, int delta, String ref, Instant at) {
        CentralStockMovementEntity mv = new CentralStockMovementEntity();
        mv.setBranchId(branchId);
        mv.setMedicineId(medicineId);
        mv.setBatchNumber(batchNumber);
        mv.setMovementType(type);
        mv.setSignedDeltaUnits(delta);
        mv.setReferenceId(ref);
        mv.setOccurredAt(at != null ? at : Instant.now());
        stockMovementRepository.save(mv);
    }

    public CatalogueDeltaDto buildDeltaForBranch(String branchId) {
        BranchEntity branch = branchRepository.findById(branchId)
                .orElseThrow(() -> new IllegalArgumentException("Unknown branch: " + branchId));

        List<MedicineDto> medicines = medicineRepository.findAll().stream()
                .map(m -> new MedicineDto(
                        m.getMedicineId(), m.getGenericName(), m.getBrandName(), m.getStrength(),
                        m.getDosageForm(), m.isPrescriptionOnly(), m.getBarcode(),
                        m.getStripsPerBox(), m.getTabletsPerStrip(), m.getBaseTabletPrice(),
                        m.getSupplierLeadTimeDays(), m.getSafetyStockUnits(), m.getCatalogVersion()))
                .toList();

        List<PriceUpdateDto> prices = priceListRepository.findByRegionCode(branch.getRegionCode()).stream()
                .map(p -> new PriceUpdateDto(p.getRegionCode(), p.getMedicineId(), p.getTabletPrice(), p.getEffectiveAt()))
                .toList();

        List<RecallDto> recalls = recallRepository.findAllByOrderByRecalledAtDesc().stream()
                .map(r -> new RecallDto(r.getRecallId(), r.getBatchNumber(), r.getMedicineId(), r.getReason(), r.getRecalledAt(), r.getIssuedBy()))
                .toList();

        List<StockTransferDto> incoming = transferRepository.findByDestinationBranchIdAndStatusNot(branchId, TransferStatus.RECEIVED).stream()
                .map(t -> new StockTransferDto(
                        t.getTransferId(), t.getSourceBranchId(), t.getDestinationBranchId(),
                        t.getMedicineId(), t.getBatchNumber(), t.getDispatchedQuantityUnits(),
                        t.getReceivedQuantityUnits(), t.getStatus(), t.getDispatchedAt(), t.getReceivedAt(), t.getDiscrepancyNote()))
                .toList();

        return new CatalogueDeltaDto(Instant.now(), medicines, prices, recalls, incoming);
    }

    private ConflictReportDto toDto(ConflictRecordEntity c) {
        return new ConflictReportDto(
                c.getConflictId(), c.getBranchId(), c.getConflictType(),
                c.getMedicineId(), c.getBatchNumber(), c.getReferenceReceipt(),
                c.getAffectedUnits(), c.getFinancialDifference(), c.getDescription(),
                c.isResolved(), c.getDetectedAt()
        );
    }
}
