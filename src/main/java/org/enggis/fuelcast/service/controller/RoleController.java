package org.enggis.fuelcast.service.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.enggis.fuelcast.service.dto.request.RoleRequest;
import org.enggis.fuelcast.service.dto.response.ApiResponse;
import org.enggis.fuelcast.service.dto.response.PagedResponse;
import org.enggis.fuelcast.service.dto.response.RoleResponse;
import org.enggis.fuelcast.service.service.RoleService;
import org.springframework.data.domain.Page;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

@RestController
@RequiredArgsConstructor
@RequestMapping("/roles")
@Tag(name = "Role Management", description = "Database-driven role management endpoints")
public class RoleController {

    private final RoleService roleService;

    @PostMapping
    @PreAuthorize("hasRole('ADMIN') or hasAuthority('ROLES:CREATE')")
    @Operation(summary = "Create role")
    public ResponseEntity<ApiResponse<RoleResponse>> createRole(@Valid @RequestBody RoleRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.<RoleResponse>builder()
                .data(roleService.createRole(request))
                .message("Role created successfully")
                .build());
    }

    @GetMapping
    @PreAuthorize("hasAnyRole('ADMIN', 'DISTRIBUTOR', 'RETAILER') or hasAuthority('ROLES:READ')")
    @Operation(summary = "Get paginated roles")
    public ResponseEntity<ApiResponse<PagedResponse<RoleResponse>>> getAllRoles(
            @RequestParam(required = false) String name,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "25") int size) {
        Page<RoleResponse> roles = roleService.getAllRoles(name, page, size);
        PagedResponse<RoleResponse> paged = new PagedResponse<>(
                roles.getContent(), roles.getNumber(), roles.getSize(),
                roles.getTotalElements(), roles.getTotalPages(), roles.isLast());
        return ResponseEntity.ok(ApiResponse.<PagedResponse<RoleResponse>>builder()
                .data(paged)
                .message("Roles fetched successfully")
                .build());
    }

    @PutMapping("/{roleId}")
    @PreAuthorize("hasRole('ADMIN') or hasAuthority('ROLES:UPDATE')")
    @Operation(summary = "Update role")
    public ResponseEntity<ApiResponse<RoleResponse>> updateRole(
            @PathVariable UUID roleId,
            @RequestBody RoleRequest request) {
        return ResponseEntity.ok(ApiResponse.<RoleResponse>builder()
                .data(roleService.updateRole(roleId, request))
                .message("Role updated successfully")
                .build());
    }

    @GetMapping("/{roleId}")
    @PreAuthorize("hasAnyRole('ADMIN', 'DISTRIBUTOR', 'RETAILER') or hasAuthority('ROLES:READ')")
    @Operation(summary = "Get role by ID")
    public ResponseEntity<ApiResponse<RoleResponse>> getRoleById(@PathVariable UUID roleId) {
        return ResponseEntity.ok(ApiResponse.<RoleResponse>builder()
                .data(roleService.getRoleById(roleId))
                .message("Role fetched successfully")
                .build());
    }
}

