package com.pharmasync.branch.repository;

import com.pharmasync.branch.entity.SaleReturnEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.UUID;

public interface SaleReturnRepository extends JpaRepository<SaleReturnEntity, UUID> {
    List<SaleReturnEntity> findAllByOrderByReturnedAtDesc();
}
