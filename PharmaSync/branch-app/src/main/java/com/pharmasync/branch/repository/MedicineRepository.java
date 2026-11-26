package com.pharmasync.branch.repository;

import com.pharmasync.branch.entity.MedicineEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;

public interface MedicineRepository extends JpaRepository<MedicineEntity, String> {
    Optional<MedicineEntity> findByBarcode(String barcode);
    List<MedicineEntity> findByGenericNameContainingIgnoreCaseOrBrandNameContainingIgnoreCase(String generic, String brand);
}
