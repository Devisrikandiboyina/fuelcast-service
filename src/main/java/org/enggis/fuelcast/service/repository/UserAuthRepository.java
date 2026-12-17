package org.enggis.fuelcast.service.repository;

import java.util.List;
import org.springframework.data.repository.query.Param;
import org.springframework.data.jpa.repository.Query;
import org.enggis.fuelcast.service.entity.UserAuthEntity;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

public interface UserAuthRepository extends JpaRepository<UserAuthEntity, UUID> {

    @EntityGraph(attributePaths = {"user", "roleEntity"})
    Optional<UserAuthEntity> findByUserNameAndTenantIdAndIsDeletedFalse(String userName, String tenantId);

    @EntityGraph(attributePaths = {"user", "roleEntity"})
    Optional<UserAuthEntity> findFirstByUserNameAndIsDeletedFalse(String userName);

    Optional<UserAuthEntity> findByForgetPasswordOtpAndIsDeletedFalse(String forgetPasswordOtp);
    Optional<UserAuthEntity> findByActivationTokenAndIsDeletedFalse(String activationToken);
    Optional<UserAuthEntity> findByUserIdAndTenantIdAndIsDeletedFalse(UUID userId, String tenantId);

    /** Accounts whose phone number ends with these ten digits, however the number was typed. */
    @Query("""
            SELECT a FROM UserAuthEntity a JOIN FETCH a.user u
            WHERE a.isDeleted = false AND u.isDeleted = false
              AND (:tenantId IS NULL OR a.tenantId = :tenantId)
              AND replace(replace(replace(u.phoneNumber, ' ', ''), '-', ''), '+', '') LIKE concat('%', :lastTenDigits)
            """)
    List<UserAuthEntity> findAllByPhone(@Param("lastTenDigits") String lastTenDigits, @Param("tenantId") String tenantId);
}
