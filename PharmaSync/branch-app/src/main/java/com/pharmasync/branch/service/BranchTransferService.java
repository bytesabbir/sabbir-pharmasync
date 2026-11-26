package com.pharmasync.branch.service;

import com.pharmasync.branch.entity.BatchEntity;
import com.pharmasync.branch.entity.StockMovementEntity;
import com.pharmasync.branch.entity.StockTransferEntity;
import com.pharmasync.branch.pattern.state.BatchStateFactory;
import com.pharmasync.branch.repository.BatchRepository;
import com.pharmasync.branch.repository.MedicineRepository;
import com.pharmasync.branch.repository.StockMovementRepository;
import com.pharmasync.branch.repository.StockTransferRepository;
import com.pharmasync.shared.dto.StockTransferDto;
import com.pharmasync.shared.enums.BatchStatus;
import com.pharmasync.shared.enums.OperationType;
import com.pharmasync.shared.enums.TransferStatus;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

/**
 * FR6: Branch-to-Branch Stock Transfers (DISPATCHED -> IN_TRANSIT -> RECEIVED).
 * Deducts at source on dispatch and credits destination on receipt confirmation to avoid double-counting.
 */
@Service
public class BranchTransferService {

    private final StockTransferRepository transferRepository;
    private final BatchRepository batchRepository;
    private final MedicineRepository medicineRepository;
    private final StockMovementRepository stockMovementRepository;
    private final OutboxRecorderService outboxRecorderService;
    private final String branchId;

    public BranchTransferService(
            StockTransferRepository transferRepository,
            BatchRepository batchRepository,
            MedicineRepository medicineRepository,
            StockMovementRepository stockMovementRepository,
            OutboxRecorderService outboxRecorderService,
            @Value("${pharmasync.branch.id}") String branchId) {
        this.transferRepository = transferRepository;
        this.batchRepository = batchRepository;
        this.medicineRepository = medicineRepository;
        this.stockMovementRepository = stockMovementRepository;
        this.outboxRecorderService = outboxRecorderService;
        this.branchId = branchId;
    }

    @Transactional
    public StockTransferEntity dispatchTransfer(String destinationBranchId, String batchNumber, int quantityUnits) {
        if (destinationBranchId == null || destinationBranchId.isBlank() || destinationBranchId.equals(branchId)) {
            throw new IllegalArgumentException("Destination branch must be a different valid branch.");
        }
        if (quantityUnits <= 0) {
            throw new IllegalArgumentException("Transfer quantity must be positive.");
        }

        BatchEntity batch = batchRepository.findByBranchIdAndBatchNumber(branchId, batchNumber)
                .orElseThrow(() -> new IllegalArgumentException("Batch not found at source branch: " + batchNumber));

        BatchStateFactory.from(batch).deductStock(batch, quantityUnits, LocalDate.now());
        batchRepository.save(batch);

        Instant now = Instant.now();
        UUID transferId = UUID.randomUUID();

        StockTransferEntity transfer = new StockTransferEntity();
        transfer.setTransferId(transferId);
        transfer.setSourceBranchId(branchId);
        transfer.setDestinationBranchId(destinationBranchId);
        transfer.setMedicineId(batch.getMedicineId());
        transfer.setBatchNumber(batchNumber);
        transfer.setDispatchedQuantityUnits(quantityUnits);
        transfer.setStatus(TransferStatus.DISPATCHED);
        transfer.setDispatchedAt(now);
        StockTransferEntity saved = transferRepository.save(transfer);

        StockMovementEntity move = new StockMovementEntity();
        move.setBranchId(branchId);
        move.setMedicineId(batch.getMedicineId());
        move.setBatchNumber(batchNumber);
        move.setMovementType("TRANSFER_OUT");
        move.setSignedDeltaUnits(-quantityUnits);
        move.setReferenceId("TRF-" + transferId.toString().substring(0, 8));
        move.setOccurredAt(now);
        stockMovementRepository.save(move);

        StockTransferDto payload = new StockTransferDto(
                transferId, branchId, destinationBranchId, batch.getMedicineId(), batchNumber,
                quantityUnits, null, TransferStatus.DISPATCHED, now, null, null);
        outboxRecorderService.recordOperation(OperationType.STOCK_TRANSFERRED, payload, now);

        return saved;
    }

    @Transactional
    public StockTransferEntity markInTransit(UUID transferId) {
        StockTransferEntity transfer = transferRepository.findById(transferId)
                .orElseThrow(() -> new IllegalArgumentException("Transfer not found: " + transferId));
        if (transfer.getStatus() == TransferStatus.DISPATCHED) {
            transfer.setStatus(TransferStatus.IN_TRANSIT);
            transferRepository.save(transfer);

            StockTransferDto payload = new StockTransferDto(
                    transfer.getTransferId(), transfer.getSourceBranchId(), transfer.getDestinationBranchId(),
                    transfer.getMedicineId(), transfer.getBatchNumber(), transfer.getDispatchedQuantityUnits(),
                    null, TransferStatus.IN_TRANSIT, transfer.getDispatchedAt(), null, null);
            outboxRecorderService.recordOperation(OperationType.STOCK_TRANSFERRED, payload, Instant.now());
        }
        return transfer;
    }

    @Transactional
    public StockTransferEntity confirmReceipt(UUID transferId, int receivedQuantityUnits) {
        if (receivedQuantityUnits < 0) {
            throw new IllegalArgumentException("Received quantity cannot be negative.");
        }
        StockTransferEntity transfer = transferRepository.findById(transferId)
                .orElseThrow(() -> new IllegalArgumentException("Transfer not found: " + transferId));
        if (transfer.getStatus() == TransferStatus.RECEIVED) {
            throw new IllegalStateException("Transfer already received.");
        }

        Instant now = Instant.now();
        transfer.setReceivedQuantityUnits(receivedQuantityUnits);
        transfer.setReceivedAt(now);
        transfer.setStatus(TransferStatus.RECEIVED);

        if (receivedQuantityUnits != transfer.getDispatchedQuantityUnits()) {
            int diff = receivedQuantityUnits - transfer.getDispatchedQuantityUnits();
            transfer.setDiscrepancyNote("Discrepancy detected: dispatched "
                    + transfer.getDispatchedQuantityUnits() + ", received " + receivedQuantityUnits + " (diff " + diff + ")");
        }
        transferRepository.save(transfer);

        // Credit destination branch batch
        BatchEntity destBatch = batchRepository.findByBranchIdAndBatchNumber(branchId, transfer.getBatchNumber())
                .orElseGet(() -> {
                    BatchEntity b = new BatchEntity();
                    b.setBranchId(branchId);
                    b.setMedicineId(transfer.getMedicineId());
                    b.setBatchNumber(transfer.getBatchNumber());
                    b.setExpiryDate(LocalDate.now().plusMonths(12));
                    b.setQuantityUnits(0);
                    BigDecimal medPrice = medicineRepository.findById(transfer.getMedicineId())
                            .map(m -> m.getBaseTabletPrice()).orElse(BigDecimal.TEN);
                    b.setPurchasePrice(medPrice);
                    b.setSellingPrice(medPrice);
                    b.setStatus(BatchStatus.ACTIVE);
                    return b;
                });
        destBatch.setQuantityUnits(destBatch.getQuantityUnits() + receivedQuantityUnits);
        batchRepository.save(destBatch);

        StockMovementEntity move = new StockMovementEntity();
        move.setBranchId(branchId);
        move.setMedicineId(transfer.getMedicineId());
        move.setBatchNumber(transfer.getBatchNumber());
        move.setMovementType("TRANSFER_IN");
        move.setSignedDeltaUnits(receivedQuantityUnits);
        move.setReferenceId("TRF-" + transferId.toString().substring(0, 8));
        move.setOccurredAt(now);
        stockMovementRepository.save(move);

        StockTransferDto payload = new StockTransferDto(
                transfer.getTransferId(), transfer.getSourceBranchId(), transfer.getDestinationBranchId(),
                transfer.getMedicineId(), transfer.getBatchNumber(), transfer.getDispatchedQuantityUnits(),
                receivedQuantityUnits, TransferStatus.RECEIVED, transfer.getDispatchedAt(), now, transfer.getDiscrepancyNote());
        outboxRecorderService.recordOperation(OperationType.STOCK_TRANSFERRED, payload, now);

        return transfer;
    }
}
