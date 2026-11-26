package com.pharmasync.headoffice.repository;

import com.pharmasync.headoffice.entity.RegionalPriceListEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;

public interface RegionalPriceListRepository extends JpaRepository<RegionalPriceListEntity, Long> {
    Optional<RegionalPriceListEntity> findByRegionCodeAndMedicineId(String regionCode, String medicineId);
    List<RegionalPriceListEntity> findByRegionCode(String regionCode);
}
