package com.pharmasync.headoffice.repository;

import com.pharmasync.headoffice.entity.CentralPrescriptionEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface CentralPrescriptionRepository extends JpaRepository<CentralPrescriptionEntity, Long> {
    List<CentralPrescriptionEntity> findAllByOrderByPrescriptionDateDesc();
}
