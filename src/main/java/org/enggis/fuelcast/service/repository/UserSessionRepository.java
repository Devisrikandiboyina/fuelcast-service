package org.enggis.fuelcast.service.repository;

import jakarta.persistence.LockModeType;
import org.enggis.fuelcast.service.entity.UserSessionEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface UserSessionRepository extends JpaRepository<UserSessionEntity, UUID> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT s FROM UserSessionEntity s WHERE s.refreshTokenHash = :hash")
    Optional<UserSessionEntity> findByRefreshTokenHashForUpdate(@Param("hash") String hash);

    List<UserSessionEntity> findAllByFamilyIdAndRevokedFalse(String familyId);
    List<UserSessionEntity> findAllByUser_User_IdAndRevokedFalse(UUID userId);
}

