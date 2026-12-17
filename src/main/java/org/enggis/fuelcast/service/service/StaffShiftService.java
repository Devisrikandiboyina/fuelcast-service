package org.enggis.fuelcast.service.service;

import org.enggis.fuelcast.service.dto.request.*;
import org.enggis.fuelcast.service.dto.response.ShiftAssignmentResponse;
import org.enggis.fuelcast.service.dto.response.ShiftConfigResponse;
import org.enggis.fuelcast.service.dto.response.StaffProfileResponse;
import org.enggis.fuelcast.service.enums.ShiftStatus;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

public interface StaffShiftService {
    StaffProfileResponse onboardStaff(UUID retailerId, OnboardStaffRequest request);
    StaffProfileResponse updateStaff(UUID retailerId, UUID staffId, UpdateStaffRequest request);
    StaffProfileResponse updateStaffStatus(UUID retailerId, UUID staffId, StatusUpdateRequest request);
    List<StaffProfileResponse> getStaffList(UUID retailerId, UUID stationId, Boolean isActive, String search);
    StaffProfileResponse getMyProfile();

    ShiftConfigResponse createShiftConfig(UUID stationId, ShiftConfigRequest request);
    ShiftConfigResponse updateShiftConfig(UUID stationId, UUID configId, ShiftConfigRequest request);
    ShiftConfigResponse updateShiftConfigStatus(UUID stationId, UUID configId, StatusUpdateRequest request);
    List<ShiftConfigResponse> getShiftConfigs(UUID stationId);

    ShiftAssignmentResponse createShiftAssignment(CreateShiftAssignmentRequest request);
    List<ShiftAssignmentResponse> createRosterAssignments(CreateRosterAssignmentRequest request);
    List<ShiftAssignmentResponse> getShiftAssignments(UUID stationId, LocalDate shiftDate);
    List<ShiftAssignmentResponse> getMyShifts();
    ShiftAssignmentResponse updateShiftStatus(UUID assignmentId, ShiftStatus status);
    ShiftAssignmentResponse clockIn(UUID assignmentId);
    ShiftAssignmentResponse clockOut(UUID assignmentId);
}

