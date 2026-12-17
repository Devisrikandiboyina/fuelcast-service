package org.enggis.fuelcast.service.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.enggis.fuelcast.service.dto.request.PermissionsRequest;
import org.enggis.fuelcast.service.dto.request.RevokePermissionsRequest;
import org.enggis.fuelcast.service.dto.response.ApiResponse;
import org.enggis.fuelcast.service.dto.response.PermissionsResponse;
import org.enggis.fuelcast.service.service.PermissionService;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;
import java.util.UUID;

@RestController
@RequestMapping("/permissions")
@RequiredArgsConstructor
@Tag(name = "Permission Management", description = "Database-driven RBAC permissions for roles and users")
public class PermissionController {

    private final PermissionService permissionService;

    @PostMapping
    @PreAuthorize("hasRole('ADMIN') or hasAuthority('PERMISSIONS:CREATE')")
    @Operation(summary = "Create permission")
    public ResponseEntity<ApiResponse<PermissionsResponse>> createPermission(@Valid @RequestBody PermissionsRequest request) {
        return ResponseEntity.ok(ApiResponse.<PermissionsResponse>builder()
                .data(permissionService.createPermission(request))
                .message("Permission created successfully")
                .build());
    }

    @GetMapping
    @PreAuthorize("hasRole('ADMIN') or hasAuthority('PERMISSIONS:READ')")
    @Operation(summary = "Get all permissions grouped by feature/module")
    public ResponseEntity<ApiResponse<Map<String, List<PermissionsResponse>>>> getAllPermissions(
            @RequestParam(required = false) String featureName) {
        return ResponseEntity.ok(ApiResponse.<Map<String, List<PermissionsResponse>>>builder()
                .data(permissionService.getAllPermissions(featureName))
                .message("Permissions fetched successfully")
                .build());
    }

    @PutMapping("/{permissionId}")
    @PreAuthorize("hasRole('ADMIN') or hasAuthority('PERMISSIONS:UPDATE')")
    @Operation(summary = "Update permission")
    public ResponseEntity<ApiResponse<PermissionsResponse>> updatePermission(
            @PathVariable UUID permissionId,
            @Valid @RequestBody PermissionsRequest request) {
        return ResponseEntity.ok(ApiResponse.<PermissionsResponse>builder()
                .data(permissionService.updatePermission(permissionId, request))
                .message("Permission updated successfully")
                .build());
    }

    @DeleteMapping("/{permissionId}")
    @PreAuthorize("hasRole('ADMIN') or hasAuthority('PERMISSIONS:DELETE')")
    @Operation(summary = "Delete permission")
    public ResponseEntity<ApiResponse<String>> deletePermission(@PathVariable UUID permissionId) {
        permissionService.deletePermission(permissionId);
        return ResponseEntity.ok(ApiResponse.<String>builder()
                .data("Permission deleted successfully")
                .message("Permission deleted successfully")
                .build());
    }

    @GetMapping("/role/{roleId}/all-permissions")
    @PreAuthorize("hasRole('ADMIN') or hasAuthority('PERMISSIONS:READ')")
    @Operation(summary = "Get permissions assigned to a role")
    public ResponseEntity<ApiResponse<Map<String, List<PermissionsResponse>>>> getAllPermissionsByRoleId(@PathVariable UUID roleId) {
        return ResponseEntity.ok(ApiResponse.<Map<String, List<PermissionsResponse>>>builder()
                .data(permissionService.getAllPermissionsByRoleId(roleId))
                .message("Role permissions fetched successfully")
                .build());
    }

    @PostMapping("/assign/role/{roleId}")
    @PreAuthorize("hasRole('ADMIN') or hasAuthority('PERMISSIONS:UPDATE')")
    @Operation(summary = "Assign permissions to a role")
    public ResponseEntity<ApiResponse<String>> assignPermissionsToRole(
            @PathVariable UUID roleId,
            @RequestBody List<UUID> permissionIds) {
        permissionService.assignPermissionsToRole(roleId, permissionIds);
        return ResponseEntity.ok(ApiResponse.<String>builder()
                .data("Permissions assigned successfully")
                .message("Permissions assigned successfully")
                .build());
    }

    @GetMapping("/user/{userId}/all-permissions")
    @PreAuthorize("hasAnyRole('ADMIN', 'DISTRIBUTOR', 'RETAILER') or hasAuthority('PERMISSIONS:READ')")
    @Operation(summary = "Get direct permissions assigned to a user")
    public ResponseEntity<ApiResponse<Map<String, List<PermissionsResponse>>>> getAllPermissionsByUserId(@PathVariable UUID userId) {
        return ResponseEntity.ok(ApiResponse.<Map<String, List<PermissionsResponse>>>builder()
                .data(permissionService.getAllPermissionsByUserId(userId))
                .message("User permissions fetched successfully")
                .build());
    }

    @PostMapping("/assign/user/{userId}")
    @PreAuthorize("hasAnyRole('ADMIN', 'DISTRIBUTOR', 'RETAILER') or hasAuthority('PERMISSIONS:UPDATE')")
    @Operation(summary = "Assign direct permissions to a user")
    public ResponseEntity<ApiResponse<String>> assignPermissionsToUser(
            @PathVariable UUID userId,
            @RequestBody List<UUID> permissionIds) {
        permissionService.assignPermissionsToUser(userId, permissionIds);
        return ResponseEntity.ok(ApiResponse.<String>builder()
                .data("Permissions assigned successfully")
                .message("Permissions assigned successfully")
                .build());
    }

    @DeleteMapping("/role/{roleId}/revoke-role-permissions")
    @PreAuthorize("hasRole('ADMIN') or hasAuthority('PERMISSIONS:UPDATE')")
    @Operation(summary = "Revoke permissions from a role")
    public ResponseEntity<ApiResponse<Void>> revokeRolePermissions(
            @PathVariable UUID roleId,
            @Valid @RequestBody RevokePermissionsRequest request) {
        permissionService.revokeRolePermissions(roleId, request.getPermissionIds());
        return ResponseEntity.ok(ApiResponse.<Void>builder()
                .message("Role permissions revoked successfully")
                .build());
    }

    @DeleteMapping("/user/{userId}/revoke-user-permissions")
    @PreAuthorize("hasAnyRole('ADMIN', 'DISTRIBUTOR', 'RETAILER') or hasAuthority('PERMISSIONS:UPDATE')")
    @Operation(summary = "Revoke/exclude permissions from a user")
    public ResponseEntity<ApiResponse<Void>> revokeUserPermissions(
            @PathVariable UUID userId,
            @Valid @RequestBody RevokePermissionsRequest request) {
        permissionService.revokeUserPermissions(userId, request.getPermissionIds());
        return ResponseEntity.ok(ApiResponse.<Void>builder()
                .message("User permissions revoked successfully")
                .build());
    }
}

