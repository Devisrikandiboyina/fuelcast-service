package org.enggis.fuelcast.service.service;

import org.enggis.fuelcast.service.dto.response.ApplicationLogResponse;
import org.enggis.fuelcast.service.enums.ModuleNames;
import org.enggis.fuelcast.service.enums.OperationType;
import org.springframework.data.domain.Page;

import java.util.UUID;

public interface ApplicationLogService {
    void saveLog(
            String tenantId,
            String message,
            UUID userId,
            String userName,
            OperationType operation,
            ModuleNames module,
            String entityType,
            UUID entityId,
            String previousValue,
            String latestValue,
            String ipAddress,
            String userAgent
    );

    Page<ApplicationLogResponse> getLogs(String module, int page, int size);
}

