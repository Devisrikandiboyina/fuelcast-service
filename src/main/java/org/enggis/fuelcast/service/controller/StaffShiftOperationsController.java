package org.enggis.fuelcast.service.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.enggis.fuelcast.service.dto.response.ApiResponse;
import org.enggis.fuelcast.service.dto.response.ShiftAssignmentResponse;
import org.enggis.fuelcast.service.dto.response.StaffProfileResponse;
import org.enggis.fuelcast.service.service.StaffShiftService;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/staff")
@RequiredArgsConstructor
@PreAuthorize("hasAnyRole('ADMIN', 'RETAILER', 'STAFF')")
@Tag(name = "Staff Shift Operations", description = "Staff self-service profile, assigned shifts & clock-in/clock-out")
public class StaffShiftOperationsController {

    private final StaffShiftService staffShiftService;

    @GetMapping("/my-profile")
    @Operation(summary = "Get current staff member profile")
    public ResponseEntity<ApiResponse<StaffProfileResponse>> getMyProfile() {
        return ResponseEntity.ok(ApiResponse.<StaffProfileResponse>builder()
                .data(staffShiftService.getMyProfile())
                .message("Staff profile fetched successfully")
                .build());
    }

    @GetMapping("/my-shifts")
    @Operation(summary = "List shifts assigned to the current staff member")
    public ResponseEntity<ApiResponse<List<ShiftAssignmentResponse>>> getMyShifts() {
        return ResponseEntity.ok(ApiResponse.<List<ShiftAssignmentResponse>>builder()
                .data(staffShiftService.getMyShifts())
                .message("Assigned shifts fetched successfully")
                .build());
    }

    @PostMapping("/shifts/{assignmentId}/clock-in")
    @PreAuthorize("hasAnyRole('ADMIN', 'RETAILER')")
    @Operation(summary = "Clock in to an assigned shift")
    public ResponseEntity<ApiResponse<ShiftAssignmentResponse>> clockIn(@PathVariable UUID assignmentId) {
        return ResponseEntity.ok(ApiResponse.<ShiftAssignmentResponse>builder()
                .data(staffShiftService.clockIn(assignmentId))
                .message("Clocked in successfully")
                .build());
    }

    @PostMapping("/shifts/{assignmentId}/clock-out")
    @PreAuthorize("hasAnyRole('ADMIN', 'RETAILER')")
    @Operation(summary = "Clock out of an active shift")
    public ResponseEntity<ApiResponse<ShiftAssignmentResponse>> clockOut(@PathVariable UUID assignmentId) {
        return ResponseEntity.ok(ApiResponse.<ShiftAssignmentResponse>builder()
                .data(staffShiftService.clockOut(assignmentId))
                .message("Clocked out successfully")
                .build());
    }
}

