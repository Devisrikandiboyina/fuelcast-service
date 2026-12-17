package org.enggis.fuelcast.service.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.enggis.fuelcast.service.dto.request.ModuleRequest;
import org.enggis.fuelcast.service.dto.response.ApiResponse;
import org.enggis.fuelcast.service.dto.response.ModuleResponse;
import org.enggis.fuelcast.service.service.ModuleService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/modules")
@RequiredArgsConstructor
@Tag(name = "Module Management", description = "Dynamic module registry and retrieval")
public class ModuleController {

    private final ModuleService moduleService;

    @PostMapping
    @PreAuthorize("hasRole('ADMIN') or hasAuthority('MODULES:CREATE')")
    @Operation(summary = "Create module")
    public ResponseEntity<ApiResponse<ModuleResponse>> createModule(@Valid @RequestBody ModuleRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.<ModuleResponse>builder()
                .data(moduleService.createModule(request))
                .message("Module created successfully")
                .build());
    }

    @PutMapping("/{moduleId}")
    @PreAuthorize("hasRole('ADMIN') or hasAuthority('MODULES:UPDATE')")
    @Operation(summary = "Update module")
    public ResponseEntity<ApiResponse<ModuleResponse>> updateModule(
            @PathVariable UUID moduleId,
            @RequestBody ModuleRequest request) {
        return ResponseEntity.ok(ApiResponse.<ModuleResponse>builder()
                .data(moduleService.updateModule(moduleId, request))
                .message("Module updated successfully")
                .build());
    }

    @GetMapping
    @PreAuthorize("hasRole('ADMIN') or hasAuthority('MODULES:READ')")
    @Operation(summary = "Get all tenant modules")
    public ResponseEntity<ApiResponse<List<ModuleResponse>>> getAllModules() {
        return ResponseEntity.ok(ApiResponse.<List<ModuleResponse>>builder()
                .data(moduleService.getAllModules())
                .message("Modules fetched successfully")
                .build());
    }

    @GetMapping("/my-modules")
    @Operation(summary = "Get dynamic modules accessible to the current user")
    public ResponseEntity<ApiResponse<List<ModuleResponse>>> getMyModules() {
        return ResponseEntity.ok(ApiResponse.<List<ModuleResponse>>builder()
                .data(moduleService.getMyModules())
                .message("User modules fetched successfully")
                .build());
    }
}

