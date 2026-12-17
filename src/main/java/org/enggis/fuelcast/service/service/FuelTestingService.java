package org.enggis.fuelcast.service.service;

import lombok.RequiredArgsConstructor;
import org.enggis.fuelcast.service.context.SecurityContextUtils;
import org.enggis.fuelcast.service.dto.request.FuelTestingRequest;
import org.enggis.fuelcast.service.dto.request.ReviewTestingRequest;
import org.enggis.fuelcast.service.dto.response.FuelTestingResponse;
import org.enggis.fuelcast.service.entity.DispensingPointEntity;
import org.enggis.fuelcast.service.entity.FuelTestingRecordEntity;
import org.enggis.fuelcast.service.entity.MeterReadingEntity;
import org.enggis.fuelcast.service.entity.OcrExtractionEntity;
import org.enggis.fuelcast.service.entity.OperationalAlertEntity;
import org.enggis.fuelcast.service.entity.ShiftAssignmentEntity;
import org.enggis.fuelcast.service.entity.StationEntity;
import org.enggis.fuelcast.service.entity.UserEntity;
import org.enggis.fuelcast.service.enums.AlertSeverity;
import org.enggis.fuelcast.service.enums.LedgerMovementType;
import org.enggis.fuelcast.service.enums.ShiftStatus;
import org.enggis.fuelcast.service.enums.TestingReviewStatus;
import org.enggis.fuelcast.service.exception.BusinessValidationException;
import org.enggis.fuelcast.service.exception.ResourceNotFoundException;
import org.enggis.fuelcast.service.repository.FuelTestingRecordRepository;
import org.enggis.fuelcast.service.repository.MeterReadingRepository;
import org.enggis.fuelcast.service.repository.OperationalAlertRepository;
import org.enggis.fuelcast.service.repository.ShiftAssignmentRepository;
import org.enggis.fuelcast.service.service.impl.RetailerScopeHelper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class FuelTestingService {

    public static final String EXCESS_TESTING = "EXCESS_TESTING";

    private final RetailerScopeHelper retailerScopeHelper;
    private final ShiftAssignmentRepository assignmentRepository;
    private final MeterReadingRepository readingRepository;
    private final FuelTestingRecordRepository testingRepository;
    private final OperationalAlertRepository alertRepository;
    private final OcrService ocrService;
    private final TankStockService tankStockService;
    private final NotificationService notificationService;

    @Transactional
    public FuelTestingResponse logTest(FuelTestingRequest request) {
        ShiftAssignmentEntity assignment = assignmentRepository
                .findByIdForUpdate(request.getShiftAssignmentId(), SecurityContextUtils.getTenantId())
                .filter(a -> a.getStaffProfile().getUser().getId().equals(SecurityContextUtils.getUserId()))
                .orElseThrow(() -> new ResourceNotFoundException("Shift assignment not found"));
        if (assignment.getStatus() != ShiftStatus.ACTIVE || assignment.getDispensingPoint() == null) {
            throw new BusinessValidationException("Fuel testing can be logged only while the nozzle is open for your shift");
        }
        StationEntity station = assignment.getStation();
        DispensingPointEntity point = assignment.getDispensingPoint();
        MeterReadingEntity reading = readingRepository
                .findByShiftAssignmentIdAndDispensingPointIdAndTenantIdAndIsDeletedFalse(
                        assignment.getId(), point.getId(), assignment.getTenantId())
                .orElseThrow(() -> new BusinessValidationException("Capture the opening reading first"));
        if (reading.getClosingTotalizerLiters() != null) {
            throw new BusinessValidationException("This nozzle is already closed for the shift");
        }

        Meter before = meter(request.getBeforeExtractionId(), request.getBeforeReadingLiters(), "before-testing");
        Meter after = meter(request.getAfterExtractionId(), request.getAfterReadingLiters(), "after-testing");
        BigDecimal lowest = testingRepository
                .findAllByShiftAssignmentIdInAndIsDeletedFalseOrderByTestedAt(List.of(assignment.getId())).stream()
                .map(FuelTestingRecordEntity::getAfterReading)
                .reduce(reading.getOpeningTotalizerLiters(), BigDecimal::max);
        if (before.value().compareTo(lowest) < 0) {
            throw new BusinessValidationException("The before-testing reading " + before.value()
                    + " L is below the last reading of this nozzle (" + lowest + " L)");
        }
        BigDecimal actual = after.value().subtract(before.value());
        if (actual.signum() <= 0) {
            throw new BusinessValidationException("The after-testing reading must be higher than the before-testing reading");
        }
        if (request.getReturnedToTankLiters().compareTo(actual) > 0) {
            throw new BusinessValidationException("Fuel returned to the tank cannot be more than the " + actual + " L tested");
        }

        BigDecimal limit = StationSettingsService.testingLimit(station);
        BigDecimal excess = actual.subtract(limit).max(BigDecimal.ZERO);
        String explanation = request.getStaffExplanation() == null ? "" : request.getStaffExplanation().trim();
        if (excess.signum() > 0 && explanation.isEmpty()) {
            throw new BusinessValidationException("Explain why more than " + limit + " L was tested");
        }
        FuelTestingRecordEntity saved = testingRepository.save(FuelTestingRecordEntity.builder()
                .station(station)
                .dispensingPoint(point)
                .tank(point.getTank())
                .shiftAssignment(assignment)
                .staffProfile(assignment.getStaffProfile())
                .businessDate(assignment.getShiftDate())
                .authorizedLiters(limit)
                .beforeReading(before.value())
                .beforeImageUrl(before.imageUrl())
                .afterReading(after.value())
                .afterImageUrl(after.imageUrl())
                .actualLiters(actual)
                .excessLiters(excess)
                .returnedToTankLiters(request.getReturnedToTankLiters())
                .reason(explanation)
                .reviewStatus(excess.signum() > 0 ? TestingReviewStatus.FLAGGED_EXCESS : TestingReviewStatus.APPROVED)
                .testedAt(Instant.now())
                .tenantId(assignment.getTenantId())
                .build());

        if (request.getReturnedToTankLiters().signum() > 0) {
            tankStockService.post(point.getTank(), LedgerMovementType.FUEL_TESTING_RETURN,
                    request.getReturnedToTankLiters(), saved.getId(), "Testing fuel returned from " + point.getName());
        }
        if (excess.signum() > 0) {
            String message = saved.getStaffProfile().getUser().getFirstName() + " tested " + actual + " L on "
                    + point.getName() + ", " + excess + " L above the " + limit + " L limit.";
            alertRepository.save(OperationalAlertEntity.builder()
                    .distributor(station.getDistributor()).station(station).tank(point.getTank())
                    .category(EXCESS_TESTING).severity(AlertSeverity.CRITICAL).referenceId(saved.getId())
                    .title("Excess fuel testing: " + point.getName()).message(message)
                    .tenantId(station.getTenantId()).build());
            notificationService.notifyOwner(station, "Excess fuel testing", message, "/dealer/dashboard");
        }
        return toResponse(saved);
    }

    @Transactional
    public FuelTestingResponse review(UUID testId, ReviewTestingRequest request) {
        FuelTestingRecordEntity test = testingRepository
                .findByIdAndTenantIdAndIsDeletedFalse(testId, SecurityContextUtils.getTenantId())
                .orElseThrow(() -> new ResourceNotFoundException("Fuel test not found with id: " + testId));
        retailerScopeHelper.resolveAccessibleStation(test.getStation().getId(), null);
        if (test.getReviewedAt() != null || test.getExcessLiters().signum() == 0) {
            throw new BusinessValidationException("This fuel test does not need a review");
        }
        if (test.getStaffProfile().getUser().getId().equals(SecurityContextUtils.getUserId())) {
            throw new BusinessValidationException("You cannot review your own fuel test");
        }
        test.setReviewStatus(request.getApproved() ? TestingReviewStatus.APPROVED : TestingReviewStatus.FLAGGED_EXCESS);
        test.setReviewedByUserId(SecurityContextUtils.getUserId());
        test.setReviewNotes(request.getReviewNotes());
        test.setReviewedAt(Instant.now());
        FuelTestingRecordEntity saved = testingRepository.save(test);
        alertRepository.findAllByReferenceIdAndResolvedFalseAndIsDeletedFalse(testId).forEach(alert -> {
            alert.setResolved(true);
            alert.setResolvedAt(Instant.now());
        });
        notificationService.notifyStaff(saved.getStaffProfile(),
                "Fuel test " + (request.getApproved() ? "approved" : "flagged"),
                "The owner reviewed your " + saved.getActualLiters() + " L test on "
                        + saved.getDispensingPoint().getName() + ".", "/staff/fuel-testing");
        return toResponse(saved);
    }

    @Transactional(readOnly = true)
    public List<FuelTestingResponse> getStationTests(UUID stationId, LocalDate from, LocalDate to, UUID dispensingPointId) {
        StationEntity station = retailerScopeHelper.resolveAccessibleStation(stationId, null);
        LocalDate end = to != null ? to : LocalDate.now(StaffDutyService.STATION_ZONE);
        LocalDate start = from != null ? from : end.minusDays(7);
        return testingRepository.findAllByStationIdAndBusinessDateBetweenAndIsDeletedFalseOrderByTestedAtDesc(
                station.getId(), start, end).stream()
                .filter(t -> dispensingPointId == null || t.getDispensingPoint().getId().equals(dispensingPointId))
                .map(FuelTestingService::toResponse).toList();
    }

    @Transactional(readOnly = true)
    public List<FuelTestingResponse> getMyTests(LocalDate date) {
        LocalDate day = date != null ? date : LocalDate.now(StaffDutyService.STATION_ZONE);
        return testingRepository.findAllByStaffProfileUserIdAndTenantIdAndBusinessDateAndIsDeletedFalseOrderByTestedAtDesc(
                        SecurityContextUtils.getUserId(), SecurityContextUtils.getTenantId(), day).stream()
                .map(FuelTestingService::toResponse).toList();
    }

    private record Meter(BigDecimal value, String imageUrl) {
    }

    private Meter meter(UUID extractionId, BigDecimal typed, String label) {
        if (extractionId != null) {
            OcrExtractionEntity photo = ocrService.use(extractionId);
            return new Meter(photo.getDetectedValue(), photo.getImageUrl());
        }
        if (typed == null) {
            throw new BusinessValidationException("Enter the " + label + " reading or take a photo of the meter");
        }
        return new Meter(typed, null);
    }

    static FuelTestingResponse toResponse(FuelTestingRecordEntity t) {
        DispensingPointEntity point = t.getDispensingPoint();
        UserEntity user = t.getStaffProfile().getUser();
        return new FuelTestingResponse(t.getId(), point.getId(), point.getPointCode(), point.getName(),
                point.getDispensingUnitName(), point.getFuelType(), StaffDutyService.fullName(user),
                t.getShiftAssignment().getShiftConfig().getName(), t.getBusinessDate(), t.getAuthorizedLiters(),
                t.getBeforeReading(), t.getBeforeImageUrl(), t.getAfterReading(), t.getAfterImageUrl(),
                t.getActualLiters(), t.getExcessLiters(), t.getReturnedToTankLiters(),
                t.getReason(), t.getReviewStatus(), t.getReviewNotes(), t.getReviewedAt(), t.getTestedAt());
    }
}
