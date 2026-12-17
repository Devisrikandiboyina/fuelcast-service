package org.enggis.fuelcast.service.repository;

import org.enggis.fuelcast.service.entity.UserNotificationEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public interface UserNotificationRepository extends JpaRepository<UserNotificationEntity, UUID> {

    List<UserNotificationEntity> findTop30ByUserIdAndIsDeletedFalseOrderByCreatedAtDesc(UUID userId);

    long countByUserIdAndReadAtIsNullAndIsDeletedFalse(UUID userId);

    @Modifying
    @Query("UPDATE UserNotificationEntity n SET n.readAt = :now WHERE n.userId = :userId AND n.readAt IS NULL")
    void markAllRead(@Param("userId") UUID userId, @Param("now") Instant now);
}
