package com.pharmasync.branch.repository;

import com.pharmasync.branch.entity.BranchSyncStateEntity;
import org.springframework.data.jpa.repository.JpaRepository;

public interface BranchSyncStateRepository extends JpaRepository<BranchSyncStateEntity, String> {
}
