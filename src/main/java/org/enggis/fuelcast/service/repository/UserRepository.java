package org.enggis.fuelcast.service.repository;

import org.enggis.fuelcast.service.entity.UserEntity;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;
import java.util.UUID;

public interface UserRepository extends JpaRepository<UserEntity, UUID> {

    Optional<UserEntity> findByIdAndTenantIdAndIsDeletedFalse(UUID id, String tenantId);
    Optional<UserEntity> findByEmailIgnoreCaseAndTenantIdAndIsDeletedFalse(String email, String tenantId);
    boolean existsByEmailIgnoreCaseAndTenantIdAndIsDeletedFalse(String email, String tenantId);

    @Query("""
            SELECT u FROM UserEntity u
            WHERE u.tenantId = :tenantId
              AND (:isDeleted IS NULL OR u.isDeleted = :isDeleted)
              AND (:isActive IS NULL OR u.isActive = :isActive)
              AND (:roleId IS NULL OR u.role.id = :roleId)
              AND (:distributorId IS NULL OR u.distributorId = :distributorId)
              AND (:retailerId IS NULL OR u.retailerId = :retailerId)
              AND (:search IS NULL OR LOWER(u.email) LIKE LOWER(CONCAT('%', :search, '%'))
                   OR LOWER(u.firstName) LIKE LOWER(CONCAT('%', :search, '%'))
                   OR LOWER(u.lastName) LIKE LOWER(CONCAT('%', :search, '%')))
            """)
    Page<UserEntity> searchUsers(
            @Param("tenantId") String tenantId,
            @Param("roleId") UUID roleId,
            @Param("distributorId") UUID distributorId,
            @Param("retailerId") UUID retailerId,
            @Param("isDeleted") Boolean isDeleted,
            @Param("isActive") Boolean isActive,
            @Param("search") String search,
            Pageable pageable
    );
}

