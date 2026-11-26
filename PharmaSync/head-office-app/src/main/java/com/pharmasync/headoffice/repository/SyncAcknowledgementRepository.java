package com.pharmasync.headoffice.repository;

import com.pharmasync.headoffice.entity.SyncAcknowledgementEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.UUID;

public interface SyncAcknowledgementRepository extends JpaRepository<SyncAcknowledgementEntity, UUID> {
    List<SyncAcknowledgementEntity> findAllByOrderByAcknowledgedAtDesc();
    long countByBranchId(String branchId);
}
