package com.pharmasync.branch.repository;

import com.pharmasync.branch.entity.StockTransferEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.UUID;

public interface StockTransferRepository extends JpaRepository<StockTransferEntity, UUID> {
    List<StockTransferEntity> findAllByOrderByDispatchedAtDesc();
}
