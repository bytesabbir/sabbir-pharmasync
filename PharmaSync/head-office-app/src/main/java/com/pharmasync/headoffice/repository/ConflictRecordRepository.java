package com.pharmasync.headoffice.repository;

import com.pharmasync.headoffice.entity.ConflictRecordEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.UUID;

public interface ConflictRecordRepository extends JpaRepository<ConflictRecordEntity, UUID> {
    List<ConflictRecordEntity> findAllByOrderByDetectedAtDesc();
    long countByResolvedFalse();
}
