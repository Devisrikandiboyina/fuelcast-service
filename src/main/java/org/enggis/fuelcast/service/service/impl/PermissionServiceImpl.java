package org.enggis.fuelcast.service.service.impl;

import lombok.RequiredArgsConstructor;
import org.enggis.fuelcast.service.constants.ErrorMessages;
import org.enggis.fuelcast.service.context.SecurityContextUtils;
import org.enggis.fuelcast.service.dto.request.PermissionsRequest;
import org.enggis.fuelcast.service.dto.response.PermissionsResponse;
import org.enggis.fuelcast.service.entity.*;
import org.enggis.fuelcast.service.exception.BusinessValidationException;
import org.enggis.fuelcast.service.exception.ResourceNotFoundException;
import org.enggis.fuelcast.service.mapper.PermissionMapper;
import org.enggis.fuelcast.service.repository.*;
import org.enggis.fuelcast.service.service.PermissionService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.*;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class PermissionServiceImpl implements PermissionService {

    private final PermissionRepository permissionRepository;
    private final RoleRepository roleRepository;
    private final UserRepository userRepository;
    private final ModuleRepository moduleRepository;
    private final RolePermissionRepository rolePermissionRepository;
    private final UserPermissionRepository userPermissionRepository;
    private final UserExcludedPermissionRepository userExcludedPermissionRepository;
    private final PermissionMapper permissionMapper;

    @Override
    @Transactional
    public PermissionsResponse createPermission(PermissionsRequest request) {
        String tenantId = SecurityContextUtils.getTenantId();
        String key = request.getPermissionKey().trim().toUpperCase();
        if (permissionRepository.findByPermissionKeyAndTenantIdAndIsDeletedFalse(key, tenantId).isPresent()) {
            throw new BusinessValidationException("Permission already exists with key: " + key);
        }

        ModuleEntity module = null;
        if (request.getModuleId() != null) {
            module = moduleRepository.findByIdAndTenantIdAndIsDeletedFalse(request.getModuleId(), tenantId)
                    .orElseThrow(() -> new ResourceNotFoundException(ErrorMessages.MODULE_NOT_FOUND_WITH_ID + request.getModuleId()));
        }

        PermissionEntity entity = PermissionEntity.builder()
                .permissionKey(key)
                .actionName(request.getActionName())
                .description(request.getDescription())
                .featureName(request.getFeatureName() != null ? request.getFeatureName() : (module != null ? module.getModuleKey() : "GENERAL"))
                .module(module)
                .isActive(request.getIsActive() == null || request.getIsActive())
                .tenantId(tenantId)
                .build();

        return permissionMapper.toResponse(permissionRepository.save(entity));
    }

    @Override
    @Transactional
    public PermissionsResponse updatePermission(UUID permissionId, PermissionsRequest request) {
        String tenantId = SecurityContextUtils.getTenantId();
        PermissionEntity entity = permissionRepository.findByIdAndTenantIdAndIsDeletedFalse(permissionId, tenantId)
                .orElseThrow(() -> new ResourceNotFoundException(ErrorMessages.PERMISSION_NOT_FOUND_WITH_ID + permissionId));
        if (request.getPermissionKey() != null && !request.getPermissionKey().isBlank()) {
            entity.setPermissionKey(request.getPermissionKey().trim().toUpperCase());
        }
        if (request.getActionName() != null) entity.setActionName(request.getActionName());
        if (request.getDescription() != null) entity.setDescription(request.getDescription());
        if (request.getFeatureName() != null) entity.setFeatureName(request.getFeatureName());
        if (request.getIsActive() != null) entity.setActive(request.getIsActive());
        if (request.getModuleId() != null) {
            ModuleEntity module = moduleRepository.findByIdAndTenantIdAndIsDeletedFalse(request.getModuleId(), tenantId)
                    .orElseThrow(() -> new ResourceNotFoundException(ErrorMessages.MODULE_NOT_FOUND_WITH_ID + request.getModuleId()));
            entity.setModule(module);
        }
        return permissionMapper.toResponse(permissionRepository.save(entity));
    }

    @Override
    @Transactional
    public void deletePermission(UUID permissionId) {
        String tenantId = SecurityContextUtils.getTenantId();
        PermissionEntity entity = permissionRepository.findByIdAndTenantIdAndIsDeletedFalse(permissionId, tenantId)
                .orElseThrow(() -> new ResourceNotFoundException(ErrorMessages.PERMISSION_NOT_FOUND_WITH_ID + permissionId));
        entity.setDeleted(true);
        entity.setDeletedAt(Instant.now());
        permissionRepository.save(entity);
    }

    @Override
    @Transactional(readOnly = true)
    public Map<String, List<PermissionsResponse>> getAllPermissions(String featureName) {
        String tenantId = SecurityContextUtils.getTenantId();
        List<PermissionEntity> list = (featureName != null && !featureName.isBlank())
                ? permissionRepository.findAllByTenantIdAndFeatureNameIgnoreCaseAndIsDeletedFalse(tenantId, featureName.trim())
                : permissionRepository.findAllByTenantIdAndIsDeletedFalse(tenantId);

        return list.stream()
                .map(permissionMapper::toResponse)
                .collect(Collectors.groupingBy(
                        p -> p.getFeatureName() != null ? p.getFeatureName() : "GENERAL",
                        LinkedHashMap::new,
                        Collectors.toList()
                ));
    }

    @Override
    @Transactional(readOnly = true)
    public Map<String, List<PermissionsResponse>> getAllPermissionsByRoleId(UUID roleId) {
        String tenantId = SecurityContextUtils.getTenantId();
        return rolePermissionRepository.findAllByRoleIdAndTenantIdAndIsDeletedFalse(roleId, tenantId).stream()
                .map(RolePermissionEntity::getPermission)
                .map(permissionMapper::toResponse)
                .collect(Collectors.groupingBy(
                        p -> p.getFeatureName() != null ? p.getFeatureName() : "GENERAL",
                        LinkedHashMap::new,
                        Collectors.toList()
                ));
    }

    @Override
    @Transactional(readOnly = true)
    public Map<String, List<PermissionsResponse>> getAllPermissionsByUserId(UUID userId) {
        String tenantId = SecurityContextUtils.getTenantId();
        return userPermissionRepository.findAllByUserIdAndTenantIdAndIsDeletedFalse(userId, tenantId).stream()
                .map(UserPermissionEntity::getPermission)
                .map(permissionMapper::toResponse)
                .collect(Collectors.groupingBy(
                        p -> p.getFeatureName() != null ? p.getFeatureName() : "GENERAL",
                        LinkedHashMap::new,
                        Collectors.toList()
                ));
    }

    @Override
    @Transactional
    public void assignPermissionsToRole(UUID roleId, List<UUID> permissionIds) {
        String tenantId = SecurityContextUtils.getTenantId();
        RoleEntity role = roleRepository.findByIdAndTenantIdAndIsDeletedFalse(roleId, tenantId)
                .orElseThrow(() -> new ResourceNotFoundException(ErrorMessages.ROLE_NOT_FOUND_WITH_ID + roleId));
        Set<UUID> existing = rolePermissionRepository.findAllByRoleIdAndTenantIdAndIsDeletedFalse(roleId, tenantId)
                .stream().map(rp -> rp.getPermission().getId()).collect(Collectors.toSet());

        for (UUID permId : permissionIds) {
            if (!existing.contains(permId)) {
                PermissionEntity perm = permissionRepository.findByIdAndTenantIdAndIsDeletedFalse(permId, tenantId)
                        .orElseThrow(() -> new ResourceNotFoundException(ErrorMessages.PERMISSION_NOT_FOUND_WITH_ID + permId));
                rolePermissionRepository.save(RolePermissionEntity.builder()
                        .role(role)
                        .permission(perm)
                        .tenantId(tenantId)
                        .build());
            }
        }
    }

    @Override
    @Transactional
    public void assignPermissionsToUser(UUID userId, List<UUID> permissionIds) {
        String tenantId = SecurityContextUtils.getTenantId();
        UserEntity user = userRepository.findByIdAndTenantIdAndIsDeletedFalse(userId, tenantId)
                .orElseThrow(() -> new ResourceNotFoundException(ErrorMessages.USER_NOT_FOUND_WITH_ID + userId));
        Set<UUID> existing = userPermissionRepository.findAllByUserIdAndTenantIdAndIsDeletedFalse(userId, tenantId)
                .stream().map(up -> up.getPermission().getId()).collect(Collectors.toSet());

        for (UUID permId : permissionIds) {
            if (!existing.contains(permId)) {
                PermissionEntity perm = permissionRepository.findByIdAndTenantIdAndIsDeletedFalse(permId, tenantId)
                        .orElseThrow(() -> new ResourceNotFoundException(ErrorMessages.PERMISSION_NOT_FOUND_WITH_ID + permId));
                userPermissionRepository.save(UserPermissionEntity.builder()
                        .user(user)
                        .permission(perm)
                        .tenantId(tenantId)
                        .build());
            }
        }
    }

    @Override
    @Transactional
    public void revokeRolePermissions(UUID roleId, List<UUID> permissionIds) {
        String tenantId = SecurityContextUtils.getTenantId();
        Set<UUID> targetIds = new HashSet<>(permissionIds);
        List<RolePermissionEntity> entries = rolePermissionRepository
                .findAllByRoleIdAndTenantIdAndIsDeletedFalse(roleId, tenantId);
        entries.stream()
                .filter(e -> targetIds.contains(e.getPermission().getId()))
                .forEach(e -> {
                    e.setDeleted(true);
                    e.setDeletedAt(Instant.now());
                });
        rolePermissionRepository.saveAll(entries);
    }

    @Override
    @Transactional
    public void revokeUserPermissions(UUID userId, List<UUID> permissionIds) {
        String tenantId = SecurityContextUtils.getTenantId();
        UserEntity user = userRepository.findByIdAndTenantIdAndIsDeletedFalse(userId, tenantId)
                .orElseThrow(() -> new ResourceNotFoundException(ErrorMessages.USER_NOT_FOUND_WITH_ID + userId));
        Set<UUID> targetIds = new HashSet<>(permissionIds);

        List<UserPermissionEntity> directEntries = userPermissionRepository
                .findAllByUserIdAndTenantIdAndIsDeletedFalse(userId, tenantId);
        directEntries.stream()
                .filter(e -> targetIds.contains(e.getPermission().getId()))
                .forEach(e -> {
                    e.setDeleted(true);
                    e.setDeletedAt(Instant.now());
                });
        userPermissionRepository.saveAll(directEntries);

        Set<UUID> alreadyExcluded = userExcludedPermissionRepository
                .findAllByUserIdAndTenantIdAndIsDeletedFalse(userId, tenantId)
                .stream().map(uep -> uep.getPermission().getId()).collect(Collectors.toSet());

        for (UUID permId : targetIds) {
            if (!alreadyExcluded.contains(permId)) {
                permissionRepository.findByIdAndTenantIdAndIsDeletedFalse(permId, tenantId).ifPresent(perm ->
                        userExcludedPermissionRepository.save(UserExcludedPermissionEntity.builder()
                                .user(user)
                                .permission(perm)
                                .tenantId(tenantId)
                                .build())
                );
            }
        }
    }

    @Override
    @Transactional(readOnly = true)
    public Set<String> resolveEffectivePermissionKeys(UUID userId, UUID roleId, String tenantId) {
        Set<String> keys = new LinkedHashSet<>();
        if (roleId != null) {
            rolePermissionRepository.findAllByRoleIdAndTenantIdAndIsDeletedFalse(roleId, tenantId)
                    .forEach(rp -> {
                        if (rp.getPermission().isActive() && !rp.getPermission().isDeleted()) {
                            keys.add(rp.getPermission().getPermissionKey());
                        }
                    });
        }
        if (userId != null) {
            userPermissionRepository.findAllByUserIdAndTenantIdAndIsDeletedFalse(userId, tenantId)
                    .forEach(up -> {
                        if (up.getPermission().isActive() && !up.getPermission().isDeleted()) {
                            keys.add(up.getPermission().getPermissionKey());
                        }
                    });
            userExcludedPermissionRepository.findAllByUserIdAndTenantIdAndIsDeletedFalse(userId, tenantId)
                    .forEach(uep -> keys.remove(uep.getPermission().getPermissionKey()));
        }
        return keys;
    }
}

