package com.pharmasync.branch.repository;

import com.pharmasync.branch.entity.OutboxEventEntity;
import com.pharmasync.shared.enums.SyncStatus;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface OutboxEventRepository extends JpaRepository<OutboxEventEntity, Long> {
    Optional<OutboxEventEntity> findByOperationId(UUID operationId);
    List<OutboxEventEntity> findBySyncStatusInOrderBySequenceNumberAsc(Collection<SyncStatus> statuses, Pageable pageable);
    long countBySyncStatus(SyncStatus status);
    List<OutboxEventEntity> findAllByOrderBySequenceNumberDesc();
}
