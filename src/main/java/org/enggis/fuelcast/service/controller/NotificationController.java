package org.enggis.fuelcast.service.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.enggis.fuelcast.service.dto.response.ApiResponse;
import org.enggis.fuelcast.service.dto.response.NotificationListResponse;
import org.enggis.fuelcast.service.service.NotificationService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/notifications")
@RequiredArgsConstructor
@Tag(name = "Notifications", description = "In-app notifications of the signed-in user")
public class NotificationController {

    private final NotificationService notificationService;

    @GetMapping
    @Operation(summary = "Latest notifications and the unread count")
    public ResponseEntity<ApiResponse<NotificationListResponse>> getMine() {
        return ResponseEntity.ok(ApiResponse.<NotificationListResponse>builder()
                .data(notificationService.getMine())
                .message("Notifications fetched successfully")
                .build());
    }

    @PatchMapping("/read-all")
    @Operation(summary = "Mark every notification as read")
    public ResponseEntity<ApiResponse<Void>> markAllRead() {
        notificationService.markAllRead();
        return ResponseEntity.ok(ApiResponse.<Void>builder()
                .message("Notifications marked as read")
                .build());
    }
}
