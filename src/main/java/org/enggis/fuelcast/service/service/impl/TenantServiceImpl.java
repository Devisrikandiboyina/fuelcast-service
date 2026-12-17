package org.enggis.fuelcast.service.service.impl;

import lombok.RequiredArgsConstructor;
import org.enggis.fuelcast.service.dto.request.TenantRequest;
import org.enggis.fuelcast.service.dto.response.TenantResponse;
import org.enggis.fuelcast.service.entity.TenantEntity;
import org.enggis.fuelcast.service.exception.BusinessValidationException;
import org.enggis.fuelcast.service.mapper.TenantMapper;
import org.enggis.fuelcast.service.repository.TenantRepository;
import org.enggis.fuelcast.service.service.TenantService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
public class TenantServiceImpl implements TenantService {

    private final TenantRepository tenantRepository;
    private final TenantMapper tenantMapper;

    @Override
    @Transactional
    public TenantResponse createTenant(TenantRequest request) {
        String code = request.getTenantCode().trim().toUpperCase();
        if (tenantRepository.existsByTenantCodeAndIsDeletedFalse(code)) {
            throw new BusinessValidationException("Tenant already exists with code: " + code);
        }
        TenantEntity entity = TenantEntity.builder()
                .tenantCode(code)
                .tenantId(code)
                .name(request.getName().trim())
                .isActive(request.getIsActive() == null || request.getIsActive())
                .build();
        return tenantMapper.toResponse(tenantRepository.save(entity));
    }

    @Override
    @Transactional(readOnly = true)
    public List<TenantResponse> getAllTenants() {
        return tenantRepository.findAll().stream()
                .filter(t -> !t.isDeleted())
                .map(tenantMapper::toResponse)
                .toList();
    }
}

