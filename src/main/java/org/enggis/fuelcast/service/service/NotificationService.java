package org.enggis.fuelcast.service.service;

import lombok.RequiredArgsConstructor;
import org.enggis.fuelcast.service.context.SecurityContextUtils;
import org.enggis.fuelcast.service.dto.response.NotificationListResponse;
import org.enggis.fuelcast.service.dto.response.NotificationResponse;
import org.enggis.fuelcast.service.entity.StaffProfileEntity;
import org.enggis.fuelcast.service.entity.StationEntity;
import org.enggis.fuelcast.service.entity.UserNotificationEntity;
import org.enggis.fuelcast.service.repository.UserNotificationRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class NotificationService {

    private final UserNotificationRepository notificationRepository;

    @Transactional
    public void notifyUser(UUID userId, String tenantId, String title, String message, String link) {
        if (userId == null) {
            return;
        }
        notificationRepository.save(UserNotificationEntity.builder()
                .userId(userId).title(title).message(message).link(link).tenantId(tenantId).build());
    }

    public void notifyStaff(StaffProfileEntity staff, String title, String message, String link) {
        notifyUser(staff.getUser().getId(), staff.getTenantId(), title, message, link);
    }

    public void notifyOwner(StationEntity station, String title, String message, String link) {
        notifyUser(station.getRetailer().getOwnerUserId(), station.getTenantId(), title, message, link);
    }

    @Transactional(readOnly = true)
    public NotificationListResponse getMine() {
        UUID userId = SecurityContextUtils.getUserId();
        List<NotificationResponse> items = notificationRepository
                .findTop30ByUserIdAndIsDeletedFalseOrderByCreatedAtDesc(userId).stream()
                .map(n -> new NotificationResponse(n.getId(), n.getTitle(), n.getMessage(), n.getLink(),
                        n.getReadAt() != null, n.getCreatedAt()))
                .toList();
        return new NotificationListResponse(
                notificationRepository.countByUserIdAndReadAtIsNullAndIsDeletedFalse(userId), items);
    }

    @Transactional
    public void markAllRead() {
        notificationRepository.markAllRead(SecurityContextUtils.getUserId(), Instant.now());
    }
}
