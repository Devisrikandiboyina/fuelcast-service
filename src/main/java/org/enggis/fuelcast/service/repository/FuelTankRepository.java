package org.enggis.fuelcast.service.repository;

import org.enggis.fuelcast.service.entity.FuelTankEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface FuelTankRepository extends JpaRepository<FuelTankEntity, UUID> {

    List<FuelTankEntity> findAllByStationIdAndTenantIdAndIsDeletedFalse(UUID stationId, String tenantId);

    @Query("""
            SELECT t FROM FuelTankEntity t
            JOIN FETCH t.station s
            WHERE s.distributor.id = :distributorId
              AND t.tenantId = :tenantId
              AND t.isDeleted = false
              AND s.isDeleted = false
            """)
    List<FuelTankEntity> findAllByDistributorIdAndTenantId(@Param("distributorId") UUID distributorId, @Param("tenantId") String tenantId);

    @Query("""
            SELECT t FROM FuelTankEntity t
            JOIN FETCH t.station s
            WHERE t.id = :tankId
              AND s.distributor.id = :distributorId
              AND t.tenantId = :tenantId
              AND t.isDeleted = false
            """)
    Optional<FuelTankEntity> findByIdAndDistributorIdAndTenantId(@Param("tankId") UUID tankId, @Param("distributorId") UUID distributorId, @Param("tenantId") String tenantId);
}

