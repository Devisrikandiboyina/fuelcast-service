package org.enggis.fuelcast.service.service.impl;

import lombok.RequiredArgsConstructor;
import org.enggis.fuelcast.service.constants.ErrorMessages;
import org.enggis.fuelcast.service.context.SecurityContextUtils;
import org.enggis.fuelcast.service.dto.request.RoleRequest;
import org.enggis.fuelcast.service.dto.response.RoleResponse;
import org.enggis.fuelcast.service.entity.RoleEntity;
import org.enggis.fuelcast.service.exception.BusinessValidationException;
import org.enggis.fuelcast.service.exception.ResourceNotFoundException;
import org.enggis.fuelcast.service.mapper.RoleMapper;
import org.enggis.fuelcast.service.repository.RoleRepository;
import org.enggis.fuelcast.service.service.RoleService;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

@Service
@RequiredArgsConstructor
public class RoleServiceImpl implements RoleService {

    private final RoleRepository roleRepository;
    private final RoleMapper roleMapper;

    @Override
    @Transactional
    public RoleResponse createRole(RoleRequest request) {
        String tenantId = SecurityContextUtils.getTenantId();
        String name = request.getName().trim().toUpperCase();
        if (roleRepository.findByNameIgnoreCaseAndTenantIdAndIsDeletedFalse(name, tenantId).isPresent()) {
            throw new BusinessValidationException(ErrorMessages.ROLE_ALREADY_EXISTS_WITH_NAME + name);
        }
        RoleEntity entity = RoleEntity.builder()
                .name(name)
                .description(request.getDescription())
                .isActive(request.getIsActive() == null || request.getIsActive())
                .tenantId(tenantId)
                .build();
        return roleMapper.toResponse(roleRepository.save(entity));
    }

    @Override
    @Transactional
    public RoleResponse updateRole(UUID roleId, RoleRequest request) {
        String tenantId = SecurityContextUtils.getTenantId();
        RoleEntity entity = roleRepository.findByIdAndTenantIdAndIsDeletedFalse(roleId, tenantId)
                .orElseThrow(() -> new ResourceNotFoundException(ErrorMessages.ROLE_NOT_FOUND_WITH_ID + roleId));
        if (request.getName() != null && !request.getName().isBlank()) {
            entity.setName(request.getName().trim().toUpperCase());
        }
        if (request.getDescription() != null) {
            entity.setDescription(request.getDescription());
        }
        if (request.getIsActive() != null) {
            entity.setActive(request.getIsActive());
        }
        return roleMapper.toResponse(roleRepository.save(entity));
    }

    @Override
    @Transactional(readOnly = true)
    public RoleResponse getRoleById(UUID roleId) {
        String tenantId = SecurityContextUtils.getTenantId();
        RoleEntity entity = roleRepository.findByIdAndTenantIdAndIsDeletedFalse(roleId, tenantId)
                .orElseThrow(() -> new ResourceNotFoundException(ErrorMessages.ROLE_NOT_FOUND_WITH_ID + roleId));
        return roleMapper.toResponse(entity);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<RoleResponse> getAllRoles(String name, int page, int size) {
        String tenantId = SecurityContextUtils.getTenantId();
        PageRequest pageable = PageRequest.of(page, size);
        Page<RoleEntity> result = (name != null && !name.isBlank())
                ? roleRepository.findAllByTenantIdAndNameContainingIgnoreCaseAndIsDeletedFalse(tenantId, name.trim(), pageable)
                : roleRepository.findAllByTenantIdAndIsDeletedFalse(tenantId, pageable);
        return result.map(roleMapper::toResponse);
    }
}

