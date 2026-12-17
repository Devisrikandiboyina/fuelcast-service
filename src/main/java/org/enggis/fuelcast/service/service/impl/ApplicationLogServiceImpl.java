package org.enggis.fuelcast.service.service.impl;

import lombok.RequiredArgsConstructor;
import org.enggis.fuelcast.service.context.SecurityContextUtils;
import org.enggis.fuelcast.service.dto.response.ApplicationLogResponse;
import org.enggis.fuelcast.service.entity.ApplicationLogEntity;
import org.enggis.fuelcast.service.enums.ModuleNames;
import org.enggis.fuelcast.service.enums.OperationType;
import org.enggis.fuelcast.service.mapper.ApplicationLogMapper;
import org.enggis.fuelcast.service.repository.ApplicationLogRepository;
import org.enggis.fuelcast.service.service.ApplicationLogService;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class ApplicationLogServiceImpl implements ApplicationLogService {

    private final ApplicationLogRepository applicationLogRepository;
    private final ApplicationLogMapper applicationLogMapper;

    @Override
    @Transactional
    public void saveLog(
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
    ) {
        ApplicationLogEntity entity = ApplicationLogEntity.builder()
                .timestamp(Instant.now())
                .tenantId(tenantId)
                .userId(userId)
                .userName(userName)
                .operation(operation != null ? operation.name() : null)
                .module(module != null ? module.name() : null)
                .entityType(entityType)
                .entityId(entityId)
                .message(message)
                .previousValue(previousValue)
                .latestValue(latestValue)
                .ipAddress(ipAddress)
                .userAgent(userAgent)
                .build();
        applicationLogRepository.save(entity);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<ApplicationLogResponse> getLogs(String module, int page, int size) {
        String tenantId = SecurityContextUtils.getTenantId();
        PageRequest pageable = PageRequest.of(page, size);
        Page<ApplicationLogEntity> logs = (module != null && !module.isBlank())
                ? applicationLogRepository.findAllByTenantIdAndModuleOrderByTimestampDesc(tenantId, module.trim(), pageable)
                : applicationLogRepository.findAllByTenantIdOrderByTimestampDesc(tenantId, pageable);
        return logs.map(applicationLogMapper::toResponse);
    }
}

