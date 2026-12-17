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

    private final RetailerScopeHelper retailerScopeHelper;
    private final ShiftAssignmentRepository assignmentRepository;
    private final MeterReadingRepository readingRepository;
    private final FuelTestingRecordRepository testingRepository;
    private final OperationalAlertRepository alertRepository;
    private final OcrService ocrService;
    private final TankStockService tankStockService;
    private final ShiftPaymentService paymentService;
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

        OcrExtractionEntity before = ocrService.use(request.getBeforeExtractionId());
        OcrExtractionEntity after = ocrService.use(request.getAfterExtractionId());
        BigDecimal lowest = testingRepository
                .findAllByShiftAssignmentIdInAndIsDeletedFalseOrderByTestedAt(List.of(assignment.getId())).stream()
                .map(FuelTestingRecordEntity::getAfterReading)
                .reduce(reading.getOpeningTotalizerLiters(), BigDecimal::max);
        if (before.getDetectedValue().compareTo(lowest) < 0) {
            throw new BusinessValidationException("The before-testing reading " + before.getDetectedValue()
                    + " L is below the last reading of this nozzle (" + lowest + " L)");
        }
        BigDecimal actual = after.getDetectedValue().subtract(before.getDetectedValue());
        if (actual.signum() <= 0) {
            throw new BusinessValidationException("The after-testing reading must be higher than the before-testing reading");
        }
        if (request.getReturnedToTankLiters().compareTo(actual) > 0) {
            throw new BusinessValidationException("Fuel returned to the tank cannot be more than the " + actual + " L tested");
        }

        BigDecimal limit = StationSettingsService.testingLimit(station);
        BigDecimal excess = actual.subtract(limit).max(BigDecimal.ZERO);
        FuelTestingRecordEntity saved = testingRepository.save(FuelTestingRecordEntity.builder()
                .station(station)
                .dispensingPoint(point)
                .shiftAssignment(assignment)
                .staffProfile(assignment.getStaffProfile())
                .businessDate(assignment.getShiftDate())
                .authorizedLiters(limit)
                .beforeReading(before.getDetectedValue())
                .beforeImageUrl(before.getImageUrl())
                .afterReading(after.getDetectedValue())
                .afterImageUrl(after.getImageUrl())
                .actualLiters(actual)
                .excessLiters(excess)
                .returnedToTankLiters(request.getReturnedToTankLiters())
                .reason(request.getReason().trim())
                .reviewStatus(excess.signum() > 0 ? TestingReviewStatus.PENDING_REVIEW : TestingReviewStatus.WITHIN_LIMIT)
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
                    .category("FUEL_TESTING").severity(AlertSeverity.WARNING)
                    .title("Excess fuel testing: " + point.getName()).message(message)
                    .tenantId(station.getTenantId()).build());
            notificationService.notifyOwner(station, "Excess fuel testing", message, "/dealer/dashboard");
        }
        return toResponse(saved);
    }

    @Transactional
    public FuelTestingResponse review(UUID stationId, UUID testId, ReviewTestingRequest request) {
        StationEntity station = retailerScopeHelper.resolveAccessibleStation(stationId, null);
        FuelTestingRecordEntity test = testingRepository.findByIdAndStationIdAndIsDeletedFalse(testId, station.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Fuel test not found with id: " + testId));
        if (test.getReviewStatus() != TestingReviewStatus.PENDING_REVIEW) {
            throw new BusinessValidationException("This fuel test does not need a review");
        }
        test.setReviewStatus(request.getApproved() ? TestingReviewStatus.APPROVED : TestingReviewStatus.REJECTED);
        test.setReviewedByUserId(SecurityContextUtils.getUserId());
        test.setReviewNotes(request.getReviewNotes());
        test.setReviewedAt(Instant.now());
        FuelTestingRecordEntity saved = testingRepository.saveAndFlush(test);
        paymentService.recalculate(saved.getShiftAssignment());
        notificationService.notifyStaff(saved.getStaffProfile(),
                "Fuel test " + (request.getApproved() ? "approved" : "rejected"),
                "The owner reviewed your " + saved.getActualLiters() + " L test on "
                        + saved.getDispensingPoint().getName() + ".", "/staff/fuel-testing");
        return toResponse(saved);
    }

    @Transactional(readOnly = true)
    public List<FuelTestingResponse> getStationTests(UUID stationId, LocalDate from, LocalDate to) {
        StationEntity station = retailerScopeHelper.resolveAccessibleStation(stationId, null);
        LocalDate end = to != null ? to : LocalDate.now(StaffDutyService.STATION_ZONE);
        LocalDate start = from != null ? from : end.minusDays(7);
        return testingRepository.findAllByStationIdAndBusinessDateBetweenAndIsDeletedFalseOrderByTestedAtDesc(
                station.getId(), start, end).stream().map(FuelTestingService::toResponse).toList();
    }

    static FuelTestingResponse toResponse(FuelTestingRecordEntity t) {
        DispensingPointEntity point = t.getDispensingPoint();
        UserEntity user = t.getStaffProfile().getUser();
        return new FuelTestingResponse(t.getId(), point.getId(), point.getPointCode(), point.getName(),
                point.getDispensingUnitName(), point.getFuelType(), StaffDutyService.fullName(user),
                t.getShiftAssignment().getShiftConfig().getName(), t.getBusinessDate(), t.getAuthorizedLiters(),
                t.getBeforeReading(), t.getBeforeImageUrl(), t.getAfterReading(), t.getAfterImageUrl(),
                t.getActualLiters(), t.getExcessLiters(), t.getReturnedToTankLiters(), t.nonBillableLiters(),
                t.getReason(), t.getReviewStatus(), t.getReviewNotes(), t.getTestedAt());
    }
}
