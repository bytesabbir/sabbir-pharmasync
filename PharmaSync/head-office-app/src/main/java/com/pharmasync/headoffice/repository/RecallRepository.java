package com.pharmasync.headoffice.repository;

import com.pharmasync.headoffice.entity.RecallEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;

public interface RecallRepository extends JpaRepository<RecallEntity, String> {
    Optional<RecallEntity> findByBatchNumber(String batchNumber);
    List<RecallEntity> findAllByOrderByRecalledAtDesc();
}
