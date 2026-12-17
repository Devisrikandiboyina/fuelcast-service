package org.enggis.fuelcast.service.repository;

import org.enggis.fuelcast.service.entity.StationEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import jakarta.persistence.LockModeType;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface StationRepository extends JpaRepository<StationEntity, UUID> {
    Optional<StationEntity> findByIdAndDistributorIdAndTenantIdAndIsDeletedFalse(UUID id, UUID distributorId, String tenantId);
    Optional<StationEntity> findByIdAndRetailerIdAndTenantIdAndIsDeletedFalse(UUID id, UUID retailerId, String tenantId);
    Optional<StationEntity> findByIdAndTenantIdAndIsDeletedFalse(UUID id, String tenantId);
    List<StationEntity> findAllByDistributorIdAndTenantIdAndIsDeletedFalse(UUID distributorId, String tenantId);
    List<StationEntity> findAllByRetailerIdAndTenantIdAndIsDeletedFalse(UUID retailerId, String tenantId);
    List<StationEntity> findAllByTenantIdAndIsDeletedFalse(String tenantId);
    long countByRetailerIdAndTenantIdAndIsDeletedFalse(UUID retailerId, String tenantId);
    long countByDistributorIdAndTenantIdAndIsDeletedFalse(UUID distributorId, String tenantId);
    long countByTenantIdAndIsDeletedFalse(String tenantId);
    boolean existsByStationCodeIgnoreCaseAndTenantIdAndIsDeletedFalse(String stationCode, String tenantId);

    /** Serializes roster writes for one station so two requests cannot book the same nozzle or person. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT s FROM StationEntity s WHERE s.id = :id AND s.tenantId = :tenantId")
    Optional<StationEntity> findByIdForUpdate(@Param("id") UUID id, @Param("tenantId") String tenantId);
}
