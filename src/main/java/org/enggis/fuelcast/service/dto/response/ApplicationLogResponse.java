package org.enggis.fuelcast.service.dto.response;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;
import java.util.UUID;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ApplicationLogResponse {

    private UUID id;
    private Instant timestamp;
    private String tenantId;
    private UUID userId;
    private String userName;
    private String module;
    private String operation;
    private String entityType;
    private UUID entityId;
    private String message;
    private String previousValue;
    private String latestValue;
    private String ipAddress;
}

