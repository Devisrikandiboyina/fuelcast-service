package org.enggis.fuelcast.service.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.enggis.fuelcast.service.dto.request.*;
import org.enggis.fuelcast.service.dto.response.ApiResponse;
import org.enggis.fuelcast.service.dto.response.ShiftAssignmentResponse;
import org.enggis.fuelcast.service.dto.response.ShiftConfigResponse;
import org.enggis.fuelcast.service.dto.response.StaffProfileResponse;
import org.enggis.fuelcast.service.enums.ShiftStatus;
import org.enggis.fuelcast.service.service.StaffShiftService;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/retailer")
@RequiredArgsConstructor
@PreAuthorize("hasAnyRole('ADMIN', 'RETAILER')")
@Tag(name = "Staff Onboarding & Shifts", description = "Staff onboarding, explicit manager authorities, shift templates & assignments")
public class StaffManagementController {

    private final StaffShiftService staffShiftService;

    @PostMapping("/staff")
    @Operation(summary = "Onboard a new station staff member and provision user account")
    public ResponseEntity<ApiResponse<StaffProfileResponse>> onboardStaff(
            @RequestParam(required = false) UUID retailerId,
            @Valid @RequestBody OnboardStaffRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.<StaffProfileResponse>builder()
                .data(staffShiftService.onboardStaff(retailerId, request))
                .message("Staff onboarded successfully")
                .build());
    }

    @GetMapping("/staff")
    @Operation(summary = "List onboarded staff members with station/status filters")
    public ResponseEntity<ApiResponse<List<StaffProfileResponse>>> getStaffList(
            @RequestParam(required = false) UUID retailerId,
            @RequestParam(required = false) UUID stationId,
            @RequestParam(required = false) Boolean isActive,
            @RequestParam(required = false) String search) {
        return ResponseEntity.ok(ApiResponse.<List<StaffProfileResponse>>builder()
                .data(staffShiftService.getStaffList(retailerId, stationId, isActive, search))
                .message("Staff list fetched successfully")
                .build());
    }

    @PutMapping("/staff/{staffId}")
    @Operation(summary = "Update staff profile, station assignment, bunk manager status & explicit approval permission")
    public ResponseEntity<ApiResponse<StaffProfileResponse>> updateStaff(
            @RequestParam(required = false) UUID retailerId,
            @PathVariable UUID staffId,
            @RequestBody UpdateStaffRequest request) {
        return ResponseEntity.ok(ApiResponse.<StaffProfileResponse>builder()
                .data(staffShiftService.updateStaff(retailerId, staffId, request))
                .message("Staff profile updated successfully")
                .build());
    }

    @PatchMapping("/staff/{staffId}/status")
    @Operation(summary = "Activate or deactivate a staff member")
    public ResponseEntity<ApiResponse<StaffProfileResponse>> updateStaffStatus(
            @RequestParam(required = false) UUID retailerId,
            @PathVariable UUID staffId,
            @Valid @RequestBody StatusUpdateRequest request) {
        return ResponseEntity.ok(ApiResponse.<StaffProfileResponse>builder()
                .data(staffShiftService.updateStaffStatus(retailerId, staffId, request))
                .message("Staff status updated successfully")
                .build());
    }

    @PostMapping("/stations/{stationId}/shifts/configs")
    @Operation(summary = "Configure a daily shift template (supports overnight shifts)")
    public ResponseEntity<ApiResponse<ShiftConfigResponse>> createShiftConfig(
            @PathVariable UUID stationId,
            @Valid @RequestBody ShiftConfigRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.<ShiftConfigResponse>builder()
                .data(staffShiftService.createShiftConfig(stationId, request))
                .message("Shift configuration created successfully")
                .build());
    }

    @GetMapping("/stations/{stationId}/shifts/configs")
    @Operation(summary = "List shift configurations for a station")
    public ResponseEntity<ApiResponse<List<ShiftConfigResponse>>> getShiftConfigs(@PathVariable UUID stationId) {
        return ResponseEntity.ok(ApiResponse.<List<ShiftConfigResponse>>builder()
                .data(staffShiftService.getShiftConfigs(stationId))
                .message("Shift configurations fetched successfully")
                .build());
    }

    @PutMapping("/stations/{stationId}/shifts/configs/{configId}")
    @Operation(summary = "Update shift template timings and overnight handling")
    public ResponseEntity<ApiResponse<ShiftConfigResponse>> updateShiftConfig(
            @PathVariable UUID stationId,
            @PathVariable UUID configId,
            @RequestBody ShiftConfigRequest request) {
        return ResponseEntity.ok(ApiResponse.<ShiftConfigResponse>builder()
                .data(staffShiftService.updateShiftConfig(stationId, configId, request))
                .message("Shift configuration updated successfully")
                .build());
    }

    @PatchMapping("/stations/{stationId}/shifts/configs/{configId}/status")
    @Operation(summary = "Activate or deactivate a shift template")
    public ResponseEntity<ApiResponse<ShiftConfigResponse>> updateShiftConfigStatus(
            @PathVariable UUID stationId,
            @PathVariable UUID configId,
            @Valid @RequestBody StatusUpdateRequest request) {
        return ResponseEntity.ok(ApiResponse.<ShiftConfigResponse>builder()
                .data(staffShiftService.updateShiftConfigStatus(stationId, configId, request))
                .message("Shift status updated successfully")
                .build());
    }

    @PostMapping("/shifts/assignments/bulk")
    @Operation(summary = "Assign one staff member to several nozzles of a pump for a shift (all or nothing)")
    public ResponseEntity<ApiResponse<List<ShiftAssignmentResponse>>> createRosterAssignments(
            @Valid @RequestBody CreateRosterAssignmentRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.<List<ShiftAssignmentResponse>>builder()
                .data(staffShiftService.createRosterAssignments(request))
                .message("Staff assigned successfully")
                .build());
    }

    @PostMapping("/shifts/assignments")
    @Operation(summary = "Assign staff to a station shift and dispensing point")
    public ResponseEntity<ApiResponse<ShiftAssignmentResponse>> createShiftAssignment(
            @Valid @RequestBody CreateShiftAssignmentRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.<ShiftAssignmentResponse>builder()
                .data(staffShiftService.createShiftAssignment(request))
                .message("Shift assigned successfully")
                .build());
    }

    @GetMapping("/stations/{stationId}/shifts/assignments")
    @Operation(summary = "List shift assignments for a station")
    public ResponseEntity<ApiResponse<List<ShiftAssignmentResponse>>> getShiftAssignments(
            @PathVariable UUID stationId,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate shiftDate) {
        return ResponseEntity.ok(ApiResponse.<List<ShiftAssignmentResponse>>builder()
                .data(staffShiftService.getShiftAssignments(stationId, shiftDate))
                .message("Shift assignments fetched successfully")
                .build());
    }

    @PatchMapping("/shifts/assignments/{assignmentId}/status")
    @Operation(summary = "Update shift assignment status")
    public ResponseEntity<ApiResponse<ShiftAssignmentResponse>> updateShiftStatus(
            @PathVariable UUID assignmentId,
            @RequestParam ShiftStatus status) {
        return ResponseEntity.ok(ApiResponse.<ShiftAssignmentResponse>builder()
                .data(staffShiftService.updateShiftStatus(assignmentId, status))
                .message("Shift status updated successfully")
                .build());
    }
}

