package com.pharmasync.branch.repository;

import com.pharmasync.branch.entity.PrescriptionEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface PrescriptionRepository extends JpaRepository<PrescriptionEntity, Long> {
    List<PrescriptionEntity> findAllByOrderByPrescriptionDateDesc();
}
