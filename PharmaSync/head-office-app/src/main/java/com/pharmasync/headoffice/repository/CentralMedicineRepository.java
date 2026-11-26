package com.pharmasync.headoffice.repository;

import com.pharmasync.headoffice.entity.CentralMedicineEntity;
import org.springframework.data.jpa.repository.JpaRepository;

public interface CentralMedicineRepository extends JpaRepository<CentralMedicineEntity, String> {
}
