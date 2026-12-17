package org.enggis.fuelcast.service.service.impl;

import lombok.RequiredArgsConstructor;
import org.enggis.fuelcast.service.constants.ErrorMessages;
import org.enggis.fuelcast.service.context.SecurityContextUtils;
import org.enggis.fuelcast.service.dto.request.ModuleRequest;
import org.enggis.fuelcast.service.dto.response.ModuleResponse;
import org.enggis.fuelcast.service.entity.ModuleEntity;
import org.enggis.fuelcast.service.entity.PermissionEntity;
import org.enggis.fuelcast.service.exception.BusinessValidationException;
import org.enggis.fuelcast.service.exception.ResourceNotFoundException;
import org.enggis.fuelcast.service.mapper.ModuleMapper;
import org.enggis.fuelcast.service.repository.ModuleRepository;
import org.enggis.fuelcast.service.repository.PermissionRepository;
import org.enggis.fuelcast.service.service.ModuleService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;

@Service
@RequiredArgsConstructor
public class ModuleServiceImpl implements ModuleService {

    private final ModuleRepository moduleRepository;
    private final PermissionRepository permissionRepository;
    private final ModuleMapper moduleMapper;

    @Override
    @Transactional
    public ModuleResponse createModule(ModuleRequest request) {
        String tenantId = SecurityContextUtils.getTenantId();
        String key = request.getModuleKey().trim().toUpperCase();
        if (moduleRepository.findByModuleKeyIgnoreCaseAndTenantIdAndIsDeletedFalse(key, tenantId).isPresent()) {
            throw new BusinessValidationException("Module already exists with key: " + key);
        }
        ModuleEntity entity = ModuleEntity.builder()
                .moduleKey(key)
                .name(request.getName().trim())
                .routePath(request.getRoutePath())
                .icon(request.getIcon())
                .displayOrder(request.getDisplayOrder())
                .description(request.getDescription())
                .isActive(request.getIsActive() == null || request.getIsActive())
                .tenantId(tenantId)
                .build();
        return moduleMapper.toResponse(moduleRepository.save(entity));
    }

    @Override
    @Transactional
    public ModuleResponse updateModule(UUID moduleId, ModuleRequest request) {
        String tenantId = SecurityContextUtils.getTenantId();
        ModuleEntity entity = moduleRepository.findByIdAndTenantIdAndIsDeletedFalse(moduleId, tenantId)
                .orElseThrow(() -> new ResourceNotFoundException(ErrorMessages.MODULE_NOT_FOUND_WITH_ID + moduleId));
        if (request.getName() != null) entity.setName(request.getName().trim());
        if (request.getRoutePath() != null) entity.setRoutePath(request.getRoutePath());
        if (request.getIcon() != null) entity.setIcon(request.getIcon());
        entity.setDisplayOrder(request.getDisplayOrder());
        if (request.getDescription() != null) entity.setDescription(request.getDescription());
        if (request.getIsActive() != null) entity.setActive(request.getIsActive());
        return moduleMapper.toResponse(moduleRepository.save(entity));
    }

    @Override
    @Transactional(readOnly = true)
    public List<ModuleResponse> getAllModules() {
        String tenantId = SecurityContextUtils.getTenantId();
        return moduleRepository.findAllByTenantIdAndIsDeletedFalseOrderByDisplayOrderAsc(tenantId)
                .stream()
                .map(moduleMapper::toResponse)
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public List<ModuleResponse> getAccessibleModulesForPermissions(Set<String> effectivePermissions, String tenantId) {
        if (effectivePermissions == null || effectivePermissions.isEmpty()) {
            return List.of();
        }
        List<ModuleEntity> activeModules = moduleRepository
                .findAllByTenantIdAndIsActiveTrueAndIsDeletedFalseOrderByDisplayOrderAsc(tenantId);
        List<PermissionEntity> allPermissions = permissionRepository.findAllByTenantIdAndIsDeletedFalse(tenantId);

        Map<UUID, List<String>> actionsByModule = new HashMap<>();
        for (PermissionEntity p : allPermissions) {
            if (p.getModule() != null && effectivePermissions.contains(p.getPermissionKey())) {
                String action = p.getActionName() != null ? p.getActionName() : p.getPermissionKey();
                actionsByModule.computeIfAbsent(p.getModule().getId(), k -> new ArrayList<>()).add(action);
            }
        }

        List<ModuleResponse> result = new ArrayList<>();
        for (ModuleEntity mod : activeModules) {
            List<String> actions = actionsByModule.get(mod.getId());
            if (actions != null && !actions.isEmpty()) {
                ModuleResponse resp = moduleMapper.toResponse(mod);
                resp.setActions(actions);
                result.add(resp);
            }
        }
        return result;
    }

    @Override
    @Transactional(readOnly = true)
    public List<ModuleResponse> getMyModules() {
        var details = SecurityContextUtils.getCurrentUserDetails();
        return getAccessibleModulesForPermissions(details.getPermissions(), details.getTenantId());
    }
}

