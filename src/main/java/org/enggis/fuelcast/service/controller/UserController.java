package org.enggis.fuelcast.service.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.enggis.fuelcast.service.dto.request.StatusUpdateRequest;
import org.enggis.fuelcast.service.dto.request.UpdatePasswordRequest;
import org.enggis.fuelcast.service.dto.request.UserRequest;
import org.enggis.fuelcast.service.dto.response.ApiResponse;
import org.enggis.fuelcast.service.dto.response.PagedResponse;
import org.enggis.fuelcast.service.dto.response.UserResponse;
import org.enggis.fuelcast.service.service.UserService;
import org.springframework.data.domain.Page;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

@RestController
@RequestMapping("/users")
@RequiredArgsConstructor
@Tag(name = "User Management", description = "Shared user management, entitlements & profile endpoints")
public class UserController {

    private final UserService userService;

    @PostMapping
    @PreAuthorize("hasAnyRole('ADMIN', 'DISTRIBUTOR', 'RETAILER') or hasAuthority('USERS:CREATE')")
    @Operation(summary = "Create user")
    public ResponseEntity<ApiResponse<UserResponse>> createUser(@Validated @RequestBody UserRequest request) {
        UserResponse response = userService.createUser(request);
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.<UserResponse>builder()
                .data(response)
                .message("User created successfully")
                .build());
    }

    @GetMapping(value = {"/get-user", "/entitlements"})
    @Operation(summary = "Get current authenticated user with dynamic modules and permissions")
    public ResponseEntity<ApiResponse<UserResponse>> getCurrentUser() {
        UserResponse response = userService.getCurrentUser();
        return ResponseEntity.ok(ApiResponse.<UserResponse>builder()
                .data(response)
                .message("User fetched successfully")
                .build());
    }

    @GetMapping("/{userId}")
    @PreAuthorize("hasAnyRole('ADMIN', 'DISTRIBUTOR', 'RETAILER') or hasAuthority('USERS:READ')")
    @Operation(summary = "Get user by ID")
    public ResponseEntity<ApiResponse<UserResponse>> getUserById(@PathVariable UUID userId) {
        return ResponseEntity.ok(ApiResponse.<UserResponse>builder()
                .data(userService.getUserById(userId))
                .message("User fetched successfully")
                .build());
    }

    @PutMapping("/{userId}")
    @PreAuthorize("hasAnyRole('ADMIN', 'DISTRIBUTOR', 'RETAILER') or hasAuthority('USERS:UPDATE')")
    @Operation(summary = "Update user")
    public ResponseEntity<ApiResponse<UserResponse>> updateUser(
            @PathVariable UUID userId,
            @RequestBody UserRequest request) {
        return ResponseEntity.ok(ApiResponse.<UserResponse>builder()
                .data(userService.updateUser(userId, request))
                .message("User updated successfully")
                .build());
    }

    @PutMapping("/update-password")
    @Operation(summary = "Update own password")
    public ResponseEntity<ApiResponse<String>> updatePassword(@Valid @RequestBody UpdatePasswordRequest request) {
        userService.updatePassword(request);
        return ResponseEntity.ok(ApiResponse.<String>builder()
                .data("Password updated successfully")
                .message("Password updated successfully")
                .build());
    }

    @PutMapping("/{userId}/theme")
    @Operation(summary = "Update user UI theme preferences")
    public ResponseEntity<ApiResponse<UserResponse>> updateTheme(
            @PathVariable UUID userId,
            @RequestBody Object theme) {
        return ResponseEntity.ok(ApiResponse.<UserResponse>builder()
                .data(userService.updateTheme(userId, theme))
                .message("Theme updated successfully")
                .build());
    }

    @GetMapping
    @PreAuthorize("hasAnyRole('ADMIN', 'DISTRIBUTOR', 'RETAILER') or hasAuthority('USERS:READ')")
    @Operation(summary = "Get users with tenant and ownership filters")
    public ResponseEntity<ApiResponse<PagedResponse<UserResponse>>> getAllUsersWithFilters(
            @RequestParam(required = false) UUID roleId,
            @RequestParam(required = false) UUID distributorId,
            @RequestParam(required = false) UUID retailerId,
            @RequestParam(required = false) String search,
            @RequestParam(required = false) String isDeleted,
            @RequestParam(required = false) Boolean isActive,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "25") int size) {

        Page<UserResponse> result = userService.getAllUsersWithFilters(
                roleId, distributorId, retailerId, search, isDeleted, isActive, page, size);

        PagedResponse<UserResponse> paged = new PagedResponse<>(
                result.getContent(), result.getNumber(), result.getSize(),
                result.getTotalElements(), result.getTotalPages(), result.isLast());

        return ResponseEntity.ok(ApiResponse.<PagedResponse<UserResponse>>builder()
                .data(paged)
                .message("Users fetched successfully")
                .build());
    }

    @PatchMapping("/{userId}/status")
    @PreAuthorize("hasAnyRole('ADMIN', 'DISTRIBUTOR', 'RETAILER') or hasAuthority('USERS:UPDATE')")
    @Operation(summary = "Activate or deactivate user")
    public ResponseEntity<ApiResponse<UserResponse>> updateUserStatus(
            @PathVariable UUID userId,
            @Valid @RequestBody StatusUpdateRequest request) {
        return ResponseEntity.ok(ApiResponse.<UserResponse>builder()
                .data(userService.updateUserStatus(userId, request))
                .message("User status updated successfully")
                .build());
    }
}

