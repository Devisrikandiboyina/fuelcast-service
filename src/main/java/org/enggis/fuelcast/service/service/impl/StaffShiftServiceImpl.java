package org.enggis.fuelcast.service.service.impl;

import org.enggis.fuelcast.service.service.ShiftClosingService;
import lombok.RequiredArgsConstructor;
import org.enggis.fuelcast.service.constants.AppConstants;
import org.enggis.fuelcast.service.context.SecurityContextUtils;
import org.enggis.fuelcast.service.dto.request.*;
import org.enggis.fuelcast.service.dto.response.ShiftAssignmentResponse;
import org.enggis.fuelcast.service.dto.response.ShiftConfigResponse;
import org.enggis.fuelcast.service.dto.response.StaffCurrentAssignmentResponse;
import org.enggis.fuelcast.service.dto.response.StaffProfileResponse;
import org.enggis.fuelcast.service.entity.*;
import org.enggis.fuelcast.service.enums.DutyStatus;
import org.enggis.fuelcast.service.enums.ShiftStatus;
import org.enggis.fuelcast.service.exception.BusinessValidationException;
import org.enggis.fuelcast.service.exception.ResourceNotFoundException;
import org.enggis.fuelcast.service.exception.UnauthorizedAccessException;
import org.enggis.fuelcast.service.repository.*;
import org.enggis.fuelcast.service.service.DailySalesService;
import org.enggis.fuelcast.service.service.MailService;
import org.enggis.fuelcast.service.service.PermissionService;
import org.enggis.fuelcast.service.service.StaffShiftService;
import org.enggis.fuelcast.service.utils.PasswordUtils;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.*;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class StaffShiftServiceImpl implements StaffShiftService {

    private static final String PERM_CORRECTION_APPROVE = "READING_CORRECTION:APPROVE";
    private static final String PERM_TANK_DIP = "TANK_DIP:CREATE";
    private static final ZoneId STATION_ZONE = ZoneId.of("Asia/Kolkata");

    private final RetailerScopeHelper retailerScopeHelper;
    private final StaffProfileRepository staffProfileRepository;
    private final StationRepository stationRepository;
    private final ShiftConfigRepository shiftConfigRepository;
    private final ShiftAssignmentRepository shiftAssignmentRepository;
    private final DispensingPointRepository dispensingPointRepository;
    private final RoleRepository roleRepository;
    private final PermissionRepository permissionRepository;
    private final UserRepository userRepository;
    private final UserAuthRepository userAuthRepository;
    private final PermissionService permissionService;
    private final DailySalesService dailySalesService;
    private final ShiftClosingService shiftClosingService;
    private final PasswordEncoder passwordEncoder;
    private final MailService mailService;

    @Override
    @Transactional
    public StaffProfileResponse onboardStaff(UUID retailerId, OnboardStaffRequest request) {
        RetailerEntity retailer = retailerScopeHelper.resolveRetailer(retailerId);
        StationEntity station = retailerScopeHelper.resolveAccessibleStation(request.getStationId(), retailer.getId());
        String tenantId = retailer.getTenantId();
        String email = request.getEmail().trim().toLowerCase();

        if (userRepository.existsByEmailIgnoreCaseAndTenantIdAndIsDeletedFalse(email, tenantId)) {
            throw new BusinessValidationException("A user already exists with email: " + email);
        }

        String empCode = (request.getEmployeeCode() != null && !request.getEmployeeCode().isBlank())
                ? request.getEmployeeCode().trim().toUpperCase()
                : "EMP-" + (1000 + ThreadLocalRandom.current().nextInt(9000));

        if (staffProfileRepository.existsByEmployeeCodeIgnoreCaseAndTenantIdAndIsDeletedFalse(empCode, tenantId)) {
            throw new BusinessValidationException("Employee code already exists: " + empCode);
        }

        RoleEntity staffRole = roleRepository
                .findByNameIgnoreCaseAndTenantIdAndIsDeletedFalse(AppConstants.ROLE_STAFF, tenantId)
                .orElseThrow(() -> new ResourceNotFoundException("STAFF role is not initialized"));

        UserEntity user = userRepository.save(UserEntity.builder()
                .firstName(request.getFirstName().trim())
                .lastName(request.getLastName() != null ? request.getLastName().trim() : "")
                .phoneNumber(request.getPhoneNumber())
                .email(email)
                .role(staffRole)
                .distributorId(retailer.getDistributor().getId())
                .retailerId(retailer.getId())
                .assignedStationId(station.getId())
                .isBunkManager(request.isBunkManager())
                .isActive(true)
                .tenantId(tenantId)
                .build());

        String rawPassword = (request.getInitialPassword() != null && !request.getInitialPassword().isBlank())
                ? request.getInitialPassword()
                : PasswordUtils.generateTemporaryPassword();
        String activationToken = request.isSendActivationEmail() ? UUID.randomUUID().toString() : null;

        userAuthRepository.save(UserAuthEntity.builder()
                .userName(email)
                .firstName(user.getFirstName())
                .lastName(user.getLastName())
                .encodedPassword(passwordEncoder.encode(rawPassword))
                .user(user)
                .roleEntity(staffRole)
                .activationToken(activationToken)
                .isActivated(!request.isSendActivationEmail())
                .isActive(true)
                .tenantId(tenantId)
                .build());

        // Explicit RBAC grants only when requested: the Bunk Manager title alone never grants them
        if (request.isGrantCorrectionApproval()) {
            setPermission(user, PERM_CORRECTION_APPROVE, true);
        }
        if (request.isGrantTankDip()) {
            setPermission(user, PERM_TANK_DIP, true);
        }

        if (request.isSendActivationEmail() && activationToken != null) {
            mailService.sendActivationEmail(email, user.getFirstName(), activationToken);
        }

        StaffProfileEntity profile = staffProfileRepository.save(StaffProfileEntity.builder()
                .user(user)
                .retailer(retailer)
                .station(station)
                .employeeCode(empCode)
                .designation(request.getDesignation() != null ? request.getDesignation().trim() : "Pump Attendant")
                .preferredShiftType(request.getPreferredShiftType())
                .emergencyContact(request.getEmergencyContact())
                .joiningDate(request.getJoiningDate() != null ? request.getJoiningDate() : LocalDate.now())
                .isBunkManager(request.isBunkManager())
                .isActive(true)
                .tenantId(tenantId)
                .build());

        return toStaffResponse(profile);
    }

    @Override
    @Transactional
    public StaffProfileResponse updateStaff(UUID retailerId, UUID staffId, UpdateStaffRequest request) {
        RetailerEntity retailer = retailerScopeHelper.resolveRetailer(retailerId);
        String tenantId = retailer.getTenantId();
        StaffProfileEntity profile = staffProfileRepository
                .findByIdAndRetailerIdAndTenantIdAndIsDeletedFalse(staffId, retailer.getId(), tenantId)
                .orElseThrow(() -> new ResourceNotFoundException("Staff profile not found with id: " + staffId));

        UserEntity user = profile.getUser();
        if (request.getStationId() != null) {
            StationEntity station = retailerScopeHelper.resolveAccessibleStation(request.getStationId(),
                    retailer.getId());
            profile.setStation(station);
            user.setAssignedStationId(station.getId());
        }
        if (request.getFirstName() != null)
            user.setFirstName(request.getFirstName().trim());
        if (request.getLastName() != null)
            user.setLastName(request.getLastName().trim());
        if (request.getPhoneNumber() != null)
            user.setPhoneNumber(request.getPhoneNumber());
        if (request.getDesignation() != null)
            profile.setDesignation(request.getDesignation().trim());
        if (request.getPreferredShiftType() != null)
            profile.setPreferredShiftType(request.getPreferredShiftType());
        if (request.getEmergencyContact() != null)
            profile.setEmergencyContact(request.getEmergencyContact());
        if (request.getIsBunkManager() != null) {
            profile.setBunkManager(request.getIsBunkManager());
            user.setBunkManager(request.getIsBunkManager());
        }
        if (request.getIsActive() != null) {
            profile.setActive(request.getIsActive());
            user.setActive(request.getIsActive());
            if (!request.getIsActive()) {
                cancelUpcomingAssignments(profile);
            }
        }
        if (request.getGrantCorrectionApproval() != null) {
            setPermission(user, PERM_CORRECTION_APPROVE, request.getGrantCorrectionApproval());
        }
        if (request.getGrantTankDip() != null) {
            setPermission(user, PERM_TANK_DIP, request.getGrantTankDip());
        }

        userRepository.save(user);
        return toStaffResponse(staffProfileRepository.save(profile));
    }

    @Override
    @Transactional
    public StaffProfileResponse updateStaffStatus(UUID retailerId, UUID staffId, StatusUpdateRequest request) {
        UpdateStaffRequest req = new UpdateStaffRequest();
        req.setIsActive(request.getIsActive());
        return updateStaff(retailerId, staffId, req);
    }

    @Override
    @Transactional(readOnly = true)
    public List<StaffProfileResponse> getStaffList(UUID retailerId, UUID stationId, Boolean isActive, String search) {
        RetailerEntity retailer = retailerScopeHelper.resolveRetailer(retailerId);
        List<StaffProfileEntity> all = stationId != null
                ? staffProfileRepository.findAllByStationIdAndTenantIdAndIsDeletedFalse(stationId,
                        retailer.getTenantId())
                : staffProfileRepository.findAllByRetailerIdAndTenantIdAndIsDeletedFalse(retailer.getId(),
                        retailer.getTenantId());

        Map<UUID, List<ShiftAssignmentEntity>> current = currentAssignmentsByStaff(retailer.getId(),
                retailer.getTenantId());

        return all.stream()
                .filter(s -> s.getRetailer().getId().equals(retailer.getId()))
                .filter(s -> isActive == null || s.isActive() == isActive)
                .filter(s -> search == null || search.isBlank()
                        || s.getEmployeeCode().toLowerCase().contains(search.trim().toLowerCase())
                        || s.getUser().getEmail().toLowerCase().contains(search.trim().toLowerCase())
                        || s.getUser().getFirstName().toLowerCase().contains(search.trim().toLowerCase()))
                .map(s -> toStaffResponse(s, current.getOrDefault(s.getId(), List.of())))
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public StaffProfileResponse getMyProfile() {
        StaffProfileEntity profile = staffProfileRepository
                .findByUserIdAndTenantIdAndIsDeletedFalse(SecurityContextUtils.getUserId(),
                        SecurityContextUtils.getTenantId())
                .orElseThrow(() -> new ResourceNotFoundException("Staff profile not found for current user"));
        return toStaffResponse(profile);
    }

    @Override
    @Transactional
    public ShiftConfigResponse createShiftConfig(UUID stationId, ShiftConfigRequest request) {
        StationEntity station = retailerScopeHelper.resolveAccessibleStation(stationId, null);
        boolean overnight = !request.getEndTime().isAfter(request.getStartTime());
        ShiftConfigEntity saved = shiftConfigRepository.save(ShiftConfigEntity.builder()
                .station(station)
                .name(request.getName().trim())
                .shiftType(request.getShiftType())
                .startTime(request.getStartTime())
                .endTime(request.getEndTime())
                .isOvernight(overnight)
                .isActive(true)
                .tenantId(station.getTenantId())
                .build());
        return toShiftConfigResponse(saved);
    }

    @Override
    @Transactional
    public ShiftConfigResponse updateShiftConfig(UUID stationId, UUID configId, ShiftConfigRequest request) {
        lockRoster(stationId);
        StationEntity station = retailerScopeHelper.resolveAccessibleStation(stationId, null);
        ShiftConfigEntity config = loadShiftConfig(configId, station);
        LocalTime previousStart = config.getStartTime();
        LocalTime previousEnd = config.getEndTime();
        if (request.getName() != null && !request.getName().isBlank())
            config.setName(request.getName().trim());
        if (request.getShiftType() != null)
            config.setShiftType(request.getShiftType());
        if (request.getStartTime() != null)
            config.setStartTime(request.getStartTime());
        if (request.getEndTime() != null)
            config.setEndTime(request.getEndTime());
        config.setOvernight(!config.getEndTime().isAfter(config.getStartTime()));
        ShiftConfigEntity saved = shiftConfigRepository.save(config);
        if (!previousStart.equals(saved.getStartTime()) || !previousEnd.equals(saved.getEndTime())) {
            rescheduleUpcomingAssignments(saved);
        }
        return toShiftConfigResponse(saved);
    }

    @Override
    @Transactional
    public ShiftConfigResponse updateShiftConfigStatus(UUID stationId, UUID configId, StatusUpdateRequest request) {
        lockRoster(stationId);
        StationEntity station = retailerScopeHelper.resolveAccessibleStation(stationId, null);
        ShiftConfigEntity config = loadShiftConfig(configId, station);
        if (!request.getIsActive()) {
            int upcoming = upcomingAssignments(config).size();
            if (upcoming > 0) {
                throw new BusinessValidationException(config.getName() + " has " + upcoming
                        + " upcoming roster assignment(s). Cancel them before deactivating the shift");
            }
        }
        config.setActive(request.getIsActive());
        return toShiftConfigResponse(shiftConfigRepository.save(config));
    }

    @Override
    @Transactional(readOnly = true)
    public List<ShiftConfigResponse> getShiftConfigs(UUID stationId) {
        StationEntity station = retailerScopeHelper.resolveAccessibleStation(stationId, null);
        return shiftConfigRepository
                .findAllByStationIdAndTenantIdAndIsDeletedFalseOrderByStartTimeAsc(station.getId(),
                        station.getTenantId())
                .stream().map(this::toShiftConfigResponse).toList();
    }

    @Override
    @Transactional
    public ShiftAssignmentResponse createShiftAssignment(CreateShiftAssignmentRequest request) {
        return assignStaff(request.getStationId(), request.getShiftConfigId(), request.getStaffProfileId(),
                Collections.singletonList(request.getDispensingPointId()), request.getShiftDate(), request.getNotes())
                .getFirst();
    }

    @Override
    @Transactional
    public List<ShiftAssignmentResponse> createRosterAssignments(CreateRosterAssignmentRequest request) {
        return assignStaff(request.getStationId(), request.getShiftConfigId(), request.getStaffProfileId(),
                request.getDispensingPointIds().stream().distinct().toList(), request.getShiftDate(),
                request.getNotes());
    }

    /**
     * Creates one assignment per nozzle. A {@code null} nozzle means a station-wide assignment.
     */
    private List<ShiftAssignmentResponse> assignStaff(UUID stationId, UUID shiftConfigId, UUID staffProfileId,
            List<UUID> dispensingPointIds, LocalDate shiftDate, String notes) {
        lockRoster(stationId);
        StationEntity station = retailerScopeHelper.resolveAccessibleStation(stationId, null);
        String tenantId = station.getTenantId();

        ShiftConfigEntity shiftConfig = loadShiftConfig(shiftConfigId, station);
        if (!shiftConfig.isActive()) {
            throw new BusinessValidationException(shiftConfig.getName() + " is inactive");
        }

        StaffProfileEntity staff = staffProfileRepository
                .findByIdAndRetailerIdAndTenantIdAndIsDeletedFalse(staffProfileId, station.getRetailer().getId(),
                        tenantId)
                .orElseThrow(() -> new ResourceNotFoundException("Staff profile not found with id: " + staffProfileId));
        if (!staff.isActive()) {
            throw new BusinessValidationException(fullName(staff.getUser()) + " is inactive and cannot be assigned");
        }

        ShiftWindow window = shiftWindow(shiftConfig, shiftDate);
        List<ShiftAssignmentEntity> overlapping = shiftAssignmentRepository.findOverlapping(
                station.getRetailer().getId(), tenantId, window.startAt(), window.endAt());

        List<ShiftAssignmentEntity> toSave = dispensingPointIds.stream().map(pointId -> {
            DispensingPointEntity point = pointId == null ? null : loadActivePoint(pointId, station);
            ShiftAssignmentEntity assignment = ShiftAssignmentEntity.builder()
                    .station(station)
                    .shiftConfig(shiftConfig)
                    .staffProfile(staff)
                    .dispensingPoint(point)
                    .shiftDate(shiftDate)
                    .scheduledStartAt(window.startAt())
                    .scheduledEndAt(window.endAt())
                    .status(ShiftStatus.SCHEDULED)
                    .notes(notes)
                    .tenantId(tenantId)
                    .build();
            assertNoConflict(assignment, overlapping);
            return assignment;
        }).toList();

        List<ShiftAssignmentEntity> saved = shiftAssignmentRepository.saveAll(toSave);
        shiftClosingService.linkWaitingHandovers(saved);
        return saved.stream().map(this::toShiftAssignmentResponse).toList();
    }

    @Override
    @Transactional(readOnly = true)
    public List<ShiftAssignmentResponse> getShiftAssignments(UUID stationId, LocalDate shiftDate) {
        StationEntity station = retailerScopeHelper.resolveAccessibleStation(stationId, null);
        List<ShiftAssignmentEntity> list = shiftDate != null
                ? shiftAssignmentRepository.findAllByStationIdAndShiftDateAndTenantIdAndIsDeletedFalse(
                        station.getId(), shiftDate, station.getTenantId())
                : shiftAssignmentRepository.findAllByStationIdAndTenantIdAndIsDeletedFalseOrderByScheduledStartAtDesc(
                        station.getId(), station.getTenantId());
        return list.stream().map(this::toShiftAssignmentResponse).toList();
    }

    @Override
    @Transactional(readOnly = true)
    public List<ShiftAssignmentResponse> getMyShifts() {
        StaffProfileEntity profile = staffProfileRepository
                .findByUserIdAndTenantIdAndIsDeletedFalse(SecurityContextUtils.getUserId(),
                        SecurityContextUtils.getTenantId())
                .orElseThrow(() -> new ResourceNotFoundException("Staff profile not found for current user"));
        return shiftAssignmentRepository
                .findAllByStaffProfileIdAndTenantIdAndIsDeletedFalseOrderByScheduledStartAtDesc(
                        profile.getId(), profile.getTenantId())
                .stream().map(this::toShiftAssignmentResponse).toList();
    }

    @Override
    @Transactional
    public ShiftAssignmentResponse updateShiftStatus(UUID assignmentId, ShiftStatus status) {
        ShiftAssignmentEntity assignment = shiftAssignmentRepository
                .findByIdAndTenantIdAndIsDeletedFalse(assignmentId, SecurityContextUtils.getTenantId())
                .orElseThrow(
                        () -> new ResourceNotFoundException("Shift assignment not found with id: " + assignmentId));

        retailerScopeHelper.resolveAccessibleStation(assignment.getStation().getId(), null);

        if (status == ShiftStatus.CANCELLED && assignment.getStatus() != ShiftStatus.SCHEDULED) {
            throw new BusinessValidationException("Only a scheduled assignment can be cancelled");
        }
        if (status == ShiftStatus.COMPLETED && shiftClosingService.hasLinkedHandover(assignment)) {
            throw new BusinessValidationException(
                    "The incoming staff member has not finished this handover. It completes when they accept it or the discrepancy is resolved");
        }
        if (status == ShiftStatus.ACTIVE && assignment.getActualStartAt() == null) {
            assignment.setActualStartAt(Instant.now());
        } else if (status == ShiftStatus.COMPLETED && assignment.getActualEndAt() == null) {
            assignment.setActualEndAt(Instant.now());
        }
        assignment.setStatus(status);
        ShiftAssignmentEntity saved = shiftAssignmentRepository.save(assignment);
        if (status == ShiftStatus.CANCELLED) {
            shiftClosingService.releaseHandovers(saved);
        }
        if (status == ShiftStatus.COMPLETED || status == ShiftStatus.CANCELLED) {
            dailySalesService.evaluateAndFinalizeIfAllShiftsCompleted(saved.getStation().getId(), saved.getShiftDate());
        }
        return toShiftAssignmentResponse(saved);
    }

    @Override
    @Transactional
    public ShiftAssignmentResponse clockIn(UUID assignmentId) {
        ShiftAssignmentEntity assignment = loadOwnOrManagedAssignment(assignmentId);
        if (assignment.getStatus() != ShiftStatus.SCHEDULED) {
            throw new BusinessValidationException("Only SCHEDULED shifts can be clocked in");
        }
        assignment.setStatus(ShiftStatus.ACTIVE);
        assignment.setActualStartAt(Instant.now());
        return toShiftAssignmentResponse(shiftAssignmentRepository.save(assignment));
    }

    @Override
    @Transactional
    public ShiftAssignmentResponse clockOut(UUID assignmentId) {
        ShiftAssignmentEntity assignment = loadOwnOrManagedAssignment(assignmentId);
        if (assignment.getStatus() != ShiftStatus.ACTIVE) {
            throw new BusinessValidationException("Only ACTIVE shifts can be clocked out");
        }
        assignment.setStatus(ShiftStatus.COMPLETED);
        assignment.setActualEndAt(Instant.now());
        ShiftAssignmentEntity saved = shiftAssignmentRepository.save(assignment);
        dailySalesService.evaluateAndFinalizeIfAllShiftsCompleted(saved.getStation().getId(), saved.getShiftDate());
        return toShiftAssignmentResponse(saved);
    }

    private ShiftAssignmentEntity loadOwnOrManagedAssignment(UUID assignmentId) {
        ShiftAssignmentEntity assignment = shiftAssignmentRepository
                .findByIdAndTenantIdAndIsDeletedFalse(assignmentId, SecurityContextUtils.getTenantId())
                .orElseThrow(
                        () -> new ResourceNotFoundException("Shift assignment not found with id: " + assignmentId));

        if (SecurityContextUtils.isStaff()
                && !assignment.getStaffProfile().getUser().getId().equals(SecurityContextUtils.getUserId())) {
            throw new UnauthorizedAccessException("You can only clock in/out of your own assigned shift");
        }
        retailerScopeHelper.resolveAccessibleStation(assignment.getStation().getId(), null);
        return assignment;
    }

    private void setPermission(UserEntity user, String key, boolean granted) {
        permissionRepository.findByPermissionKeyAndTenantIdAndIsDeletedFalse(key, user.getTenantId()).ifPresent(p -> {
            if (granted) {
                permissionService.assignPermissionsToUser(user.getId(), List.of(p.getId()));
            } else {
                permissionService.revokeUserPermissions(user.getId(), List.of(p.getId()));
            }
        });
    }

    /**
     * Must be the first database access of a roster write. Under MySQL's REPEATABLE READ the snapshot is taken by the
     * first plain read, so locking first guarantees the overlap check sees what the previous writer committed.
     */
    private void lockRoster(UUID stationId) {
        stationRepository.findByIdForUpdate(stationId, SecurityContextUtils.getTenantId());
    }

    private ShiftConfigEntity loadShiftConfig(UUID configId, StationEntity station) {
        return shiftConfigRepository
                .findByIdAndStationIdAndTenantIdAndIsDeletedFalse(configId, station.getId(), station.getTenantId())
                .orElseThrow(() -> new ResourceNotFoundException("Shift config not found with id: " + configId));
    }

    private DispensingPointEntity loadActivePoint(UUID pointId, StationEntity station) {
        DispensingPointEntity point = dispensingPointRepository
                .findByIdAndStationIdAndTenantIdAndIsDeletedFalse(pointId, station.getId(), station.getTenantId())
                .orElseThrow(() -> new ResourceNotFoundException("Dispensing point not found with id: " + pointId));
        if (!point.isActive()) {
            throw new BusinessValidationException(point.getName() + " is inactive and cannot be assigned");
        }
        if (point.getPump() != null && !point.getPump().isActive()) {
            throw new BusinessValidationException(point.getPump().getPumpName() + " is inactive and cannot be assigned");
        }
        return point;
    }

    private record ShiftWindow(Instant startAt, Instant endAt) {
    }

    private ShiftWindow shiftWindow(ShiftConfigEntity config, LocalDate shiftDate) {
        LocalDate endDate = config.isOvernight() ? shiftDate.plusDays(1) : shiftDate;
        return new ShiftWindow(
                ZonedDateTime.of(shiftDate, config.getStartTime(), STATION_ZONE).toInstant(),
                ZonedDateTime.of(endDate, config.getEndTime(), STATION_ZONE).toInstant());
    }

    /** A nozzle has one accountable person at a time, and a person works one shift at a time. */
    private void assertNoConflict(ShiftAssignmentEntity candidate, List<ShiftAssignmentEntity> overlapping) {
        UUID pointId = candidate.getDispensingPoint() != null ? candidate.getDispensingPoint().getId() : null;
        for (ShiftAssignmentEntity other : overlapping) {
            if (other.getId().equals(candidate.getId())) {
                continue;
            }
            UUID otherPointId = other.getDispensingPoint() != null ? other.getDispensingPoint().getId() : null;
            boolean samePerson = other.getStaffProfile().getId().equals(candidate.getStaffProfile().getId());
            boolean sameShift = other.getShiftConfig().getId().equals(candidate.getShiftConfig().getId())
                    && other.getShiftDate().equals(candidate.getShiftDate());
            String clash = fullName(other.getStaffProfile().getUser()) + " for " + other.getShiftConfig().getName()
                    + " on " + other.getShiftDate();

            if (pointId != null && pointId.equals(otherPointId)) {
                throw new BusinessValidationException(
                        candidate.getDispensingPoint().getName() + " is already assigned to " + clash);
            }
            if (samePerson && (!sameShift || (pointId == null && otherPointId == null))) {
                throw new BusinessValidationException("Overlapping duty: already assigned to " + clash);
            }
        }
    }

    private List<ShiftAssignmentEntity> upcomingAssignments(ShiftConfigEntity config) {
        return shiftAssignmentRepository
                .findAllByShiftConfigIdAndStatusAndScheduledEndAtAfterAndTenantIdAndIsDeletedFalse(
                        config.getId(), ShiftStatus.SCHEDULED, Instant.now(), config.getTenantId());
    }

    private void rescheduleUpcomingAssignments(ShiftConfigEntity config) {
        List<ShiftAssignmentEntity> upcoming = upcomingAssignments(config);
        for (ShiftAssignmentEntity assignment : upcoming) {
            ShiftWindow window = shiftWindow(config, assignment.getShiftDate());
            assignment.setScheduledStartAt(window.startAt());
            assignment.setScheduledEndAt(window.endAt());
        }
        shiftAssignmentRepository.saveAllAndFlush(upcoming);
        for (ShiftAssignmentEntity assignment : upcoming) {
            assertNoConflict(assignment, shiftAssignmentRepository.findOverlapping(
                    config.getStation().getRetailer().getId(), config.getTenantId(),
                    assignment.getScheduledStartAt(), assignment.getScheduledEndAt()));
        }
    }

    private void cancelUpcomingAssignments(StaffProfileEntity profile) {
        List<ShiftAssignmentEntity> upcoming = shiftAssignmentRepository
                .findAllByStaffProfileIdAndStatusAndScheduledEndAtAfterAndTenantIdAndIsDeletedFalse(
                        profile.getId(), ShiftStatus.SCHEDULED, Instant.now(), profile.getTenantId());
        upcoming.forEach(a -> a.setStatus(ShiftStatus.CANCELLED));
        shiftAssignmentRepository.saveAll(upcoming);
        upcoming.forEach(shiftClosingService::releaseHandovers);
    }

    private Map<UUID, List<ShiftAssignmentEntity>> currentAssignmentsByStaff(UUID retailerId, String tenantId) {
        Instant dayEnd = LocalDate.now(STATION_ZONE).plusDays(1).atStartOfDay(STATION_ZONE).toInstant();
        return shiftAssignmentRepository.findCurrent(retailerId, tenantId, Instant.now(), dayEnd).stream()
                .collect(Collectors.groupingBy(a -> a.getStaffProfile().getId()));
    }

    /** {@code current} is ordered by start time; work in progress wins over the next scheduled shift. */
    private StaffCurrentAssignmentResponse toCurrentAssignment(List<ShiftAssignmentEntity> current) {
        ShiftAssignmentEntity lead = current.stream()
                .filter(a -> a.getStatus() == ShiftStatus.ACTIVE).findFirst()
                .orElseGet(() -> current.isEmpty() ? null : current.getFirst());
        if (lead == null) {
            return null;
        }
        List<DispensingPointEntity> points = current.stream()
                .filter(a -> a.getShiftConfig().getId().equals(lead.getShiftConfig().getId())
                        && a.getShiftDate().equals(lead.getShiftDate()))
                .map(ShiftAssignmentEntity::getDispensingPoint)
                .filter(Objects::nonNull)
                .toList();
        Set<String> units = points.stream().map(DispensingPointEntity::getDispensingUnitName)
                .filter(name -> name != null && !name.isBlank())
                .collect(Collectors.toCollection(LinkedHashSet::new));
        return StaffCurrentAssignmentResponse.builder()
                .shiftConfigId(lead.getShiftConfig().getId())
                .shiftName(lead.getShiftConfig().getName())
                .shiftDate(lead.getShiftDate())
                .status(lead.getStatus())
                .dispensingUnitNames(List.copyOf(units))
                .dispensingPointNames(points.stream().map(DispensingPointEntity::getName).toList())
                .build();
    }

    private static DutyStatus dutyStatus(List<ShiftAssignmentEntity> current) {
        if (current.stream().anyMatch(a -> a.getStatus() == ShiftStatus.ACTIVE)) {
            return DutyStatus.ON_DUTY;
        }
        return current.stream().anyMatch(a -> a.getStatus() == ShiftStatus.HANDOVER_PENDING)
                ? DutyStatus.HANDOVER_PENDING : DutyStatus.OFF_DUTY;
    }

    private static String fullName(UserEntity u) {
        return ((u.getFirstName() != null ? u.getFirstName() : "") + " "
                + (u.getLastName() != null ? u.getLastName() : "")).trim();
    }

    private StaffProfileResponse toStaffResponse(StaffProfileEntity s) {
        return toStaffResponse(s, currentAssignmentsByStaff(s.getRetailer().getId(), s.getTenantId())
                .getOrDefault(s.getId(), List.of()));
    }

    private StaffProfileResponse toStaffResponse(StaffProfileEntity s, List<ShiftAssignmentEntity> current) {
        UserEntity u = s.getUser();
        Set<String> effectivePerms = permissionService.resolveEffectivePermissionKeys(
                u.getId(), u.getRole().getId(), s.getTenantId());

        return StaffProfileResponse.builder()
                .id(s.getId())
                .userId(u.getId())
                .retailerId(s.getRetailer().getId())
                .stationId(s.getStation().getId())
                .stationName(s.getStation().getName())
                .employeeCode(s.getEmployeeCode())
                .firstName(u.getFirstName())
                .lastName(u.getLastName())
                .fullName(fullName(u))
                .email(u.getEmail())
                .phoneNumber(u.getPhoneNumber())
                .designation(s.getDesignation())
                .preferredShiftType(s.getPreferredShiftType())
                .emergencyContact(s.getEmergencyContact())
                .joiningDate(s.getJoiningDate())
                .isBunkManager(s.isBunkManager())
                .hasCorrectionApprovalPermission(effectivePerms.contains(PERM_CORRECTION_APPROVE))
                .hasTankDipPermission(effectivePerms.contains(PERM_TANK_DIP))
                .isActive(s.isActive())
                .dutyStatus(dutyStatus(current))
                .currentAssignment(toCurrentAssignment(current))
                .build();
    }

    private ShiftConfigResponse toShiftConfigResponse(ShiftConfigEntity c) {
        return ShiftConfigResponse.builder()
                .id(c.getId())
                .stationId(c.getStation().getId())
                .name(c.getName())
                .shiftType(c.getShiftType())
                .startTime(c.getStartTime())
                .endTime(c.getEndTime())
                .isOvernight(c.isOvernight())
                .isActive(c.isActive())
                .build();
    }

    private ShiftAssignmentResponse toShiftAssignmentResponse(ShiftAssignmentEntity a) {
        UserEntity u = a.getStaffProfile().getUser();
        return ShiftAssignmentResponse.builder()
                .id(a.getId())
                .stationId(a.getStation().getId())
                .stationName(a.getStation().getName())
                .shiftConfigId(a.getShiftConfig().getId())
                .shiftName(a.getShiftConfig().getName())
                .shiftType(a.getShiftConfig().getShiftType())
                .isOvernight(a.getShiftConfig().isOvernight())
                .staffProfileId(a.getStaffProfile().getId())
                .staffUserId(u.getId())
                .staffName(fullName(u))
                .employeeCode(a.getStaffProfile().getEmployeeCode())
                .dispensingPointId(a.getDispensingPoint() != null ? a.getDispensingPoint().getId() : null)
                .dispensingPointName(a.getDispensingPoint() != null ? a.getDispensingPoint().getName() : null)
                .shiftDate(a.getShiftDate())
                .scheduledStartAt(a.getScheduledStartAt())
                .scheduledEndAt(a.getScheduledEndAt())
                .actualStartAt(a.getActualStartAt())
                .actualEndAt(a.getActualEndAt())
                .status(a.getStatus())
                .provisionalConsumptionLiters(a.getProvisionalConsumptionLiters())
                .notes(a.getNotes())
                .build();
    }
}
