package com.pharmasync.headoffice.repository;

import com.pharmasync.headoffice.entity.StockCountTaskEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.UUID;

public interface StockCountTaskRepository extends JpaRepository<StockCountTaskEntity, UUID> {
    List<StockCountTaskEntity> findAllByOrderByCreatedAtDesc();
}
