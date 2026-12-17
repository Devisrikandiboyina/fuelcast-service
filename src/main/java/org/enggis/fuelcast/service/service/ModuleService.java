package org.enggis.fuelcast.service.service;

import org.enggis.fuelcast.service.dto.request.ModuleRequest;
import org.enggis.fuelcast.service.dto.response.ModuleResponse;

import java.util.List;
import java.util.Set;
import java.util.UUID;

public interface ModuleService {
    ModuleResponse createModule(ModuleRequest request);
    ModuleResponse updateModule(UUID moduleId, ModuleRequest request);
    List<ModuleResponse> getAllModules();
    List<ModuleResponse> getAccessibleModulesForPermissions(Set<String> effectivePermissions, String tenantId);
    List<ModuleResponse> getMyModules();
}

