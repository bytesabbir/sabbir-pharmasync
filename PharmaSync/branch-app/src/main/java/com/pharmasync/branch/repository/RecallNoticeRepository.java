package com.pharmasync.branch.repository;

import com.pharmasync.branch.entity.RecallNoticeEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface RecallNoticeRepository extends JpaRepository<RecallNoticeEntity, String> {
    List<RecallNoticeEntity> findAllByOrderByRecalledAtDesc();
}
