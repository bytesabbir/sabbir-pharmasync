package com.pharmasync.branch.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.pharmasync.branch.entity.BranchSyncStateEntity;
import com.pharmasync.branch.entity.OutboxEventEntity;
import com.pharmasync.branch.repository.BranchSyncStateRepository;
import com.pharmasync.branch.repository.OutboxEventRepository;
import com.pharmasync.shared.enums.OperationType;
import com.pharmasync.shared.enums.SyncStatus;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.UUID;

/**
 * Records branch operations in the Transactional Outbox within the caller's Unit of Work.
 */
@Service
public class OutboxRecorderService {

    private final OutboxEventRepository outboxEventRepository;
    private final BranchSyncStateRepository syncStateRepository;
    private final ObjectMapper objectMapper;
    private final String branchId;

    public OutboxRecorderService(
            OutboxEventRepository outboxEventRepository,
            BranchSyncStateRepository syncStateRepository,
            ObjectMapper objectMapper,
            @Value("${pharmasync.branch.id}") String branchId) {
        this.outboxEventRepository = outboxEventRepository;
        this.syncStateRepository = syncStateRepository;
        this.objectMapper = objectMapper;
        this.branchId = branchId;
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public OutboxEventEntity recordOperation(OperationType operationType, Object payload, Instant occurredAt) {
        BranchSyncStateEntity state = syncStateRepository.findById(branchId)
                .orElseGet(() -> {
                    BranchSyncStateEntity created = new BranchSyncStateEntity();
                    created.setBranchId(branchId);
                    return syncStateRepository.save(created);
                });

        long seq = state.getNextSequenceNumber();
        state.setNextSequenceNumber(seq + 1);
        syncStateRepository.save(state);

        OutboxEventEntity event = new OutboxEventEntity();
        event.setOperationId(UUID.randomUUID());
        event.setBranchId(branchId);
        event.setOperationType(operationType);
        event.setSequenceNumber(seq);
        event.setSyncStatus(SyncStatus.PENDING);
        event.setCreatedAt(occurredAt != null ? occurredAt : Instant.now());

        try {
            event.setPayloadJson(objectMapper.writeValueAsString(payload));
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("Failed to serialize operation payload", e);
        }

        return outboxEventRepository.save(event);
    }
}
