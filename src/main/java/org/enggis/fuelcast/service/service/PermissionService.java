package org.enggis.fuelcast.service.service;

import org.enggis.fuelcast.service.dto.request.PermissionsRequest;
import org.enggis.fuelcast.service.dto.response.PermissionsResponse;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

public interface PermissionService {
    PermissionsResponse createPermission(PermissionsRequest request);
    PermissionsResponse updatePermission(UUID permissionId, PermissionsRequest request);
    void deletePermission(UUID permissionId);
    Map<String, List<PermissionsResponse>> getAllPermissions(String featureName);
    Map<String, List<PermissionsResponse>> getAllPermissionsByRoleId(UUID roleId);
    Map<String, List<PermissionsResponse>> getAllPermissionsByUserId(UUID userId);
    void assignPermissionsToRole(UUID roleId, List<UUID> permissionIds);
    void assignPermissionsToUser(UUID userId, List<UUID> permissionIds);
    void revokeRolePermissions(UUID roleId, List<UUID> permissionIds);
    void revokeUserPermissions(UUID userId, List<UUID> permissionIds);
    Set<String> resolveEffectivePermissionKeys(UUID userId, UUID roleId, String tenantId);
}

