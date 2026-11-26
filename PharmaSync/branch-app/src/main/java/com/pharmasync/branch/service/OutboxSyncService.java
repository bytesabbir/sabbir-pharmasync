package com.pharmasync.branch.service;

import com.pharmasync.branch.entity.BranchSyncStateEntity;
import com.pharmasync.branch.entity.MedicineEntity;
import com.pharmasync.branch.entity.OutboxEventEntity;
import com.pharmasync.branch.entity.StockTransferEntity;
import com.pharmasync.branch.pattern.observer.CatalogueUpdatePublisher;
import com.pharmasync.branch.repository.BranchSyncStateRepository;
import com.pharmasync.branch.repository.MedicineRepository;
import com.pharmasync.branch.repository.OutboxEventRepository;
import com.pharmasync.branch.repository.StockTransferRepository;
import com.pharmasync.shared.command.OperationEnvelope;
import com.pharmasync.shared.dto.*;
import com.pharmasync.shared.enums.SyncStatus;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.PageRequest;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.client.RestClient;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * FR4: Operation-based, idempotent, resumable synchronization engine using Spring RestClient.
 * Supports batch chunking, acknowledgement tracking, exponential backoff, and offline simulation.
 */
@Service
public class OutboxSyncService {

    private static final Logger log = LoggerFactory.getLogger(OutboxSyncService.class);

    private final OutboxEventRepository outboxRepository;
    private final BranchSyncStateRepository syncStateRepository;
    private final MedicineRepository medicineRepository;
    private final StockTransferRepository transferRepository;
    private final CatalogueUpdatePublisher catalogueUpdatePublisher;
    private final RestClient restClient;
    private final String branchId;
    private final String deviceSecret;
    private final int batchSize;

    public OutboxSyncService(
            OutboxEventRepository outboxRepository,
            BranchSyncStateRepository syncStateRepository,
            MedicineRepository medicineRepository,
            StockTransferRepository transferRepository,
            CatalogueUpdatePublisher catalogueUpdatePublisher,
            @Value("${pharmasync.headoffice.url}") String headOfficeUrl,
            @Value("${pharmasync.branch.id}") String branchId,
            @Value("${pharmasync.branch.device-secret}") String deviceSecret,
            @Value("${pharmasync.sync.batch-size:100}") int batchSize) {
        this.outboxRepository = outboxRepository;
        this.syncStateRepository = syncStateRepository;
        this.medicineRepository = medicineRepository;
        this.transferRepository = transferRepository;
        this.catalogueUpdatePublisher = catalogueUpdatePublisher;
        this.branchId = branchId;
        this.deviceSecret = deviceSecret;
        this.batchSize = batchSize;
        this.restClient = RestClient.builder()
                .baseUrl(headOfficeUrl)
                .defaultHeader("X-Branch-Id", branchId)
                .defaultHeader("X-Device-Secret", deviceSecret)
                .build();
    }

    public record SyncSummary(int sentBatches, int acknowledgedCount, int duplicateCount, int pulledUpdates, String message) {}

    public BranchSyncStateEntity getSyncState() {
        return syncStateRepository.findById(branchId).orElseGet(() -> {
            BranchSyncStateEntity state = new BranchSyncStateEntity();
            state.setBranchId(branchId);
            return syncStateRepository.save(state);
        });
    }

    @Transactional
    public BranchSyncStateEntity setSimulatedOffline(boolean offline) {
        BranchSyncStateEntity state = getSyncState();
        state.setSimulatedOffline(offline);
        return syncStateRepository.save(state);
    }

    @Scheduled(fixedDelayString = "${pharmasync.sync.interval-ms:30000}")
    public void scheduledSync() {
        BranchSyncStateEntity state = getSyncState();
        if (state.isSimulatedOffline()) {
            return;
        }
        try {
            synchronizeNow(Integer.MAX_VALUE);
        } catch (Exception ex) {
            log.debug("Scheduled sync skipped/deferred (Head Office unreachable): {}", ex.getMessage());
        }
    }

    /**
     * Synchronizes pending operations in resumable batches.
     * Passing maxBatches < Integer.MAX_VALUE allows deterministic interruption testing (QA5).
     */
    public SyncSummary synchronizeNow(int maxBatches) {
        BranchSyncStateEntity state = getSyncState();
        if (state.isSimulatedOffline()) {
            return new SyncSummary(0, 0, 0, 0, "Branch is currently in OFFLINE mode. Operations queued safely in local outbox.");
        }

        int batchesSent = 0;
        int totalAck = 0;
        int totalDup = 0;

        while (batchesSent < maxBatches) {
            List<OutboxEventEntity> pending = outboxRepository.findBySyncStatusInOrderBySequenceNumberAsc(
                    List.of(SyncStatus.PENDING, SyncStatus.FAILED),
                    PageRequest.of(0, batchSize));

            if (pending.isEmpty()) {
                break;
            }

            Instant now = Instant.now();
            List<OutboxEventEntity> ready = pending.stream()
                    .filter(e -> e.getNextRetryAt() == null || !e.getNextRetryAt().isAfter(now))
                    .toList();

            if (ready.isEmpty()) {
                break;
            }

            List<OperationEnvelope> envelopes = ready.stream()
                    .map(e -> new OperationEnvelope(
                            e.getOperationId(), e.getBranchId(), e.getOperationType(),
                            e.getPayloadJson(), e.getSequenceNumber(), e.getCreatedAt()))
                    .toList();

            SyncBatchRequest request = new SyncBatchRequest(
                    branchId,
                    UUID.randomUUID().toString(),
                    state.getLastAckSequenceNumber(),
                    envelopes
            );

            try {
                SyncBatchResponse response = restClient.post()
                        .uri("/api/sync/push")
                        .body(request)
                        .retrieve()
                        .body(SyncBatchResponse.class);

                if (response != null) {
                    markAcknowledged(ready, response);
                    batchesSent++;
                    totalAck += response.acknowledgedOperationIds().size();
                    totalDup += response.duplicateOperationIds().size();
                } else {
                    break;
                }
            } catch (Exception ex) {
                applyExponentialBackoff(ready, ex.getMessage());
                return new SyncSummary(batchesSent, totalAck, totalDup, 0,
                        "Sync interrupted/failed with backoff scheduled: " + ex.getMessage());
            }
        }

        int pulled = pullHeadOfficeUpdates();
        BranchSyncStateEntity latest = getSyncState();
        latest.setLastSuccessfulSyncAt(Instant.now());
        latest.setLastSyncError(null);
        syncStateRepository.save(latest);

        return new SyncSummary(batchesSent, totalAck, totalDup, pulled,
                "Sync complete: " + totalAck + " acked, " + totalDup + " duplicates skipped, " + pulled + " central updates applied.");
    }

    @Transactional
    protected void markAcknowledged(List<OutboxEventEntity> sent, SyncBatchResponse response) {
        Instant now = Instant.now();
        long maxSeq = getSyncState().getLastAckSequenceNumber();

        for (OutboxEventEntity event : sent) {
            if (response.acknowledgedOperationIds().contains(event.getOperationId())
                    || response.duplicateOperationIds().contains(event.getOperationId())) {
                event.setSyncStatus(SyncStatus.ACKNOWLEDGED);
                event.setAcknowledgedAt(now);
                outboxRepository.save(event);
                if (event.getSequenceNumber() > maxSeq) {
                    maxSeq = event.getSequenceNumber();
                }
            }
        }
        BranchSyncStateEntity state = getSyncState();
        state.setLastAckSequenceNumber(Math.max(state.getLastAckSequenceNumber(), maxSeq));
        syncStateRepository.save(state);
    }

    @Transactional
    protected void applyExponentialBackoff(List<OutboxEventEntity> failedEvents, String error) {
        Instant now = Instant.now();
        for (OutboxEventEntity event : failedEvents) {
            int retries = event.getRetryCount() + 1;
            long delaySeconds = Math.min(300, (long) Math.pow(2, retries) * 2L);
            event.setRetryCount(retries);
            event.setSyncStatus(SyncStatus.FAILED);
            event.setNextRetryAt(now.plusSeconds(delaySeconds));
            outboxRepository.save(event);
        }
        BranchSyncStateEntity state = getSyncState();
        state.setLastSyncError(error);
        syncStateRepository.save(state);
    }

    @Transactional
    public int pullHeadOfficeUpdates() {
        try {
            CatalogueDeltaDto delta = restClient.get()
                    .uri("/api/sync/pull?branchId=" + branchId)
                    .retrieve()
                    .body(CatalogueDeltaDto.class);

            if (delta == null) {
                return 0;
            }
            int count = 0;

            if (delta.medicines() != null) {
                for (MedicineDto dto : delta.medicines()) {
                    MedicineEntity med = medicineRepository.findById(dto.medicineId()).orElseGet(MedicineEntity::new);
                    med.setMedicineId(dto.medicineId());
                    med.setGenericName(dto.genericName());
                    med.setBrandName(dto.brandName());
                    med.setStrength(dto.strength());
                    med.setDosageForm(dto.dosageForm());
                    med.setPrescriptionOnly(dto.prescriptionOnly());
                    med.setBarcode(dto.barcode());
                    med.setStripsPerBox(dto.stripsPerBox());
                    med.setTabletsPerStrip(dto.tabletsPerStrip());
                    med.setBaseTabletPrice(dto.baseTabletPrice());
                    med.setSupplierLeadTimeDays(dto.supplierLeadTimeDays());
                    med.setSafetyStockUnits(dto.safetyStockUnits());
                    med.setCatalogVersion(dto.version());
                    med.setUpdatedAt(Instant.now());
                    medicineRepository.save(med);
                    count++;
                }
            }

            if (delta.priceUpdates() != null) {
                for (PriceUpdateDto priceUpdate : delta.priceUpdates()) {
                    catalogueUpdatePublisher.publishPriceUpdate(priceUpdate);
                    count++;
                }
            }

            if (delta.recalls() != null) {
                for (RecallDto recall : delta.recalls()) {
                    catalogueUpdatePublisher.publishBatchRecall(recall);
                    count++;
                }
            }

            if (delta.incomingTransfers() != null) {
                for (StockTransferDto trf : delta.incomingTransfers()) {
                    if (trf.destinationBranchId().equals(branchId) && !transferRepository.existsById(trf.transferId())) {
                        StockTransferEntity entity = new StockTransferEntity();
                        entity.setTransferId(trf.transferId());
                        entity.setSourceBranchId(trf.sourceBranchId());
                        entity.setDestinationBranchId(trf.destinationBranchId());
                        entity.setMedicineId(trf.medicineId());
                        entity.setBatchNumber(trf.batchNumber());
                        entity.setDispatchedQuantityUnits(trf.dispatchedQuantityUnits());
                        entity.setStatus(trf.status());
                        entity.setDispatchedAt(trf.dispatchedAt());
                        transferRepository.save(entity);
                        count++;
                    }
                }
            }

            return count;
        } catch (Exception ex) {
            log.debug("Pull from Head Office deferred: {}", ex.getMessage());
            return 0;
        }
    }
}
