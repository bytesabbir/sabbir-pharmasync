package com.pharmasync.branch.repository;

import com.pharmasync.branch.entity.StockCountEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface StockCountRepository extends JpaRepository<StockCountEntity, Long> {
    List<StockCountEntity> findAllByOrderByCountedAtDesc();
}
