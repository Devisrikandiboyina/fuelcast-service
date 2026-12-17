package org.enggis.fuelcast.service.service.impl;

import lombok.RequiredArgsConstructor;
import org.enggis.fuelcast.service.context.SecurityContextUtils;
import org.enggis.fuelcast.service.dto.request.ClosingReadingRequest;
import org.enggis.fuelcast.service.dto.request.CreateCorrectionRequest;
import org.enggis.fuelcast.service.dto.request.OpeningReadingRequest;
import org.enggis.fuelcast.service.dto.request.ReadingRevisionRequest;
import org.enggis.fuelcast.service.dto.request.ReviewCorrectionRequest;
import org.enggis.fuelcast.service.dto.response.CorrectionRequestResponse;
import org.enggis.fuelcast.service.dto.response.MeterReadingResponse;
import org.enggis.fuelcast.service.dto.response.ReadingEditState;
import org.enggis.fuelcast.service.entity.DispensingPointEntity;
import org.enggis.fuelcast.service.entity.FuelTankEntity;
import org.enggis.fuelcast.service.entity.MeterReadingEntity;
import org.enggis.fuelcast.service.entity.MeterReadingRevisionEntity;
import org.enggis.fuelcast.service.entity.OcrExtractionEntity;
import org.enggis.fuelcast.service.entity.ReadingCorrectionRequestEntity;
import org.enggis.fuelcast.service.entity.RetailerEntity;
import org.enggis.fuelcast.service.entity.ShiftAssignmentEntity;
import org.enggis.fuelcast.service.entity.StationEntity;
import org.enggis.fuelcast.service.enums.CorrectionStatus;
import org.enggis.fuelcast.service.enums.LedgerMovementType;
import org.enggis.fuelcast.service.enums.ReadingStatus;
import org.enggis.fuelcast.service.enums.ReadingType;
import org.enggis.fuelcast.service.enums.ShiftStatus;
import org.enggis.fuelcast.service.exception.BusinessValidationException;
import org.enggis.fuelcast.service.exception.ResourceNotFoundException;
import org.enggis.fuelcast.service.exception.UnauthorizedAccessException;
import org.enggis.fuelcast.service.mapper.ReadingResponseMapper;
import org.enggis.fuelcast.service.repository.DispensingPointRepository;
import org.enggis.fuelcast.service.repository.InventoryLedgerEntryRepository;
import org.enggis.fuelcast.service.repository.MeterReadingRepository;
import org.enggis.fuelcast.service.repository.MeterReadingRevisionRepository;
import org.enggis.fuelcast.service.repository.ReadingCorrectionRequestRepository;
import org.enggis.fuelcast.service.repository.ShiftAssignmentRepository;
import org.enggis.fuelcast.service.repository.StationRepository;
import org.enggis.fuelcast.service.service.DailySalesService;
import org.enggis.fuelcast.service.service.MeterReadingService;
import org.enggis.fuelcast.service.service.NotificationService;
import org.enggis.fuelcast.service.service.OcrService;
import org.enggis.fuelcast.service.service.ShiftPaymentService;
import org.enggis.fuelcast.service.service.StaffDutyService;
import org.enggis.fuelcast.service.service.TankReconciliationCalculator;
import org.enggis.fuelcast.service.service.TankStockService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class MeterReadingServiceImpl implements MeterReadingService {

    private static final int DEFAULT_EDIT_WINDOW_MINUTES = 30;

    private final RetailerScopeHelper retailerScopeHelper;
    private final MeterReadingRepository meterReadingRepository;
    private final ReadingCorrectionRequestRepository correctionRepository;
    private final MeterReadingRevisionRepository revisionRepository;
    private final ShiftAssignmentRepository shiftAssignmentRepository;
    private final DispensingPointRepository dispensingPointRepository;
    private final StationRepository stationRepository;
    private final InventoryLedgerEntryRepository ledgerRepository;
    private final StationTankServiceImpl stationTankService;
    private final DailySalesService dailySalesService;
    private final ShiftHandoverResolutionHelper handoverResolutionHelper;
    private final OcrService ocrService;
    private final TankStockService tankStockService;
    private final ShiftPaymentService shiftPaymentService;
    private final NotificationService notificationService;
    private final ReadingResponseMapper mapper;

    /** A meter value with its evidence, from a photo the server read or from a trusted non-staff caller. */
    private record MeterValue(BigDecimal value, BigDecimal ocrValue, String imageUrl, UUID extractionId) {
    }

    private MeterValue resolveValue(UUID extractionId, BigDecimal ocrValue, BigDecimal typedValue, String imageUrl) {
        if (extractionId != null) {
            OcrExtractionEntity photo = ocrService.use(extractionId);
            return new MeterValue(photo.getDetectedValue(), photo.getDetectedValue(), photo.getImageUrl(), photo.getId());
        }
        ocrService.rejectTypedValueFromStaff();
        if (typedValue == null || ocrValue == null || imageUrl == null || imageUrl.isBlank()) {
            throw new BusinessValidationException("A meter value and its photo are required");
        }
        return new MeterValue(typedValue, ocrValue, imageUrl, null);
    }

    @Override
    @Transactional
    public MeterReadingResponse captureOpeningReading(OpeningReadingRequest request) {
        String tenantId = SecurityContextUtils.getTenantId();
        UUID userId = SecurityContextUtils.getUserId();

        ShiftAssignmentEntity assignment = shiftAssignmentRepository
                .findByIdForUpdate(request.getShiftAssignmentId(), tenantId)
                .orElseThrow(() -> new ResourceNotFoundException("Shift assignment not found"));

        if (SecurityContextUtils.isStaff() && !assignment.getStaffProfile().getUser().getId().equals(userId)) {
            throw new UnauthorizedAccessException("Staff can only submit readings for their own assigned shift");
        }
        StationEntity station = retailerScopeHelper.resolveAccessibleStation(assignment.getStation().getId(), null);

        DispensingPointEntity point = dispensingPointRepository
                .findByIdAndStationIdAndTenantIdAndIsDeletedFalse(request.getDispensingPointId(), station.getId(), tenantId)
                .orElseThrow(() -> new ResourceNotFoundException("Dispensing point not found for this station"));
        if (assignment.getDispensingPoint() != null && !assignment.getDispensingPoint().getId().equals(point.getId())) {
            throw new UnauthorizedAccessException(point.getName() + " is not assigned to this shift");
        }
        if (!point.isActive() || (point.getPump() != null && !point.getPump().isActive())) {
            throw new BusinessValidationException(point.getName() + " is inactive");
        }
        if (assignment.getStatus() != ShiftStatus.SCHEDULED && assignment.getStatus() != ShiftStatus.ACTIVE) {
            throw new BusinessValidationException("This shift is already closed");
        }
        if (SecurityContextUtils.isStaff()
                && assignment.getScheduledStartAt().minus(StaffDutyService.EARLY_START).isAfter(Instant.now())) {
            throw new BusinessValidationException("This shift can be opened from one hour before it starts");
        }
        if (meterReadingRepository.findByShiftAssignmentIdAndDispensingPointIdAndTenantIdAndIsDeletedFalse(
                assignment.getId(), point.getId(), tenantId).isPresent()) {
            throw new BusinessValidationException("Opening reading already captured for this shift and dispensing point");
        }

        MeterValue meter = resolveValue(request.getOcrExtractionId(), request.getOcrDetectedValue(),
                request.getOpeningTotalizerLiters(), request.getImageUrl());
        List<String> flags = new ArrayList<>();
        meterReadingRepository
                .findTopByDispensingPointIdAndClosingTotalizerLitersIsNotNullAndTenantIdAndIsDeletedFalseOrderByClosingCapturedAtDesc(
                        point.getId(), tenantId)
                .map(MeterReadingEntity::getClosingTotalizerLiters)
                .filter(closing -> closing.compareTo(meter.value()) != 0)
                .ifPresent(closing -> flags.add(ShiftHandoverResolutionHelper.MISMATCH_PREFIX + ": opening "
                        + meter.value() + " L, previous closing " + closing + " L (diff: "
                        + meter.value().subtract(closing) + " L)"));
        if (meter.ocrValue().compareTo(meter.value()) != 0) {
            flags.add("Opening value differs from OCR extracted value");
        }

        boolean starting = assignment.getStatus() == ShiftStatus.SCHEDULED;
        if (starting) {
            assignment.setStatus(ShiftStatus.ACTIVE);
            assignment.setActualStartAt(Instant.now());
            shiftAssignmentRepository.save(assignment);
        }

        MeterReadingEntity saved = meterReadingRepository.save(MeterReadingEntity.builder()
                .station(station)
                .tank(point.getTank())
                .dispensingPoint(point)
                .shiftAssignment(assignment)
                .submittedByUserId(userId)
                .businessDate(assignment.getShiftDate())
                .openingOcrValue(meter.ocrValue())
                .openingTotalizerLiters(meter.value())
                .openingImageUrl(meter.imageUrl())
                .openingExtractionId(meter.extractionId())
                .openingCapturedAt(Instant.now())
                .status(flags.isEmpty() ? ReadingStatus.OPENING_CAPTURED : ReadingStatus.FLAGGED_INCONSISTENT)
                .flaggedInconsistent(!flags.isEmpty())
                .flagReason(flags.isEmpty() ? null : String.join("; ", flags))
                .canEdit(false)
                .tenantId(tenantId)
                .build());

        handoverResolutionHelper.compareWithOpening(saved);
        notifyShiftProgress(assignment, point, starting, flags);
        return mapper.toReadingResponse(saved);
    }

    private void notifyShiftProgress(ShiftAssignmentEntity assignment, DispensingPointEntity point, boolean starting,
            List<String> flags) {
        String who = StaffDutyService.fullName(assignment.getStaffProfile().getUser());
        boolean firstNozzle = shiftPaymentService.dutyOf(assignment).stream()
                .allMatch(a -> a.getId().equals(assignment.getId()) || a.getStatus() == ShiftStatus.SCHEDULED);
        if (starting && firstNozzle) {
            notificationService.notifyOwner(assignment.getStation(), "Shift started",
                    who + " started the " + assignment.getShiftConfig().getName() + ".", "/dealer/staff?tab=roster");
        }
        if (!flags.isEmpty()) {
            notificationService.notifyOwner(assignment.getStation(), "Opening reading needs a look",
                    point.getName() + ", " + who + ". " + String.join("; ", flags), "/dealer/handovers");
        }
    }

    @Override
    @Transactional
    public MeterReadingResponse captureClosingReading(ClosingReadingRequest request) {
        String tenantId = SecurityContextUtils.getTenantId();
        MeterReadingEntity reading = meterReadingRepository.findByIdForUpdate(request.getReadingId(), tenantId)
                .orElseThrow(() -> new ResourceNotFoundException("Meter reading not found"));
        retailerScopeHelper.resolveAccessibleStation(reading.getStation().getId(), null);

        if (SecurityContextUtils.isStaff() && !reading.getSubmittedByUserId().equals(SecurityContextUtils.getUserId())) {
            throw new UnauthorizedAccessException("Only the assigned staff member can submit the closing reading");
        }
        if (reading.getClosingTotalizerLiters() != null) {
            throw new BusinessValidationException("Closing reading is already locked; request a correction to edit");
        }
        if (SecurityContextUtils.isStaff() && reading.getShiftAssignment().getStatus() != ShiftStatus.ACTIVE) {
            throw new BusinessValidationException("This shift is not in progress");
        }

        MeterValue meter = resolveValue(request.getOcrExtractionId(), request.getOcrDetectedValue(),
                request.getClosingTotalizerLiters(), request.getImageUrl());
        if (meter.value().compareTo(reading.getOpeningTotalizerLiters()) < 0) {
            throw new BusinessValidationException("Closing reading " + meter.value()
                    + " L cannot be less than the opening reading " + reading.getOpeningTotalizerLiters() + " L");
        }

        BigDecimal consumed = meter.value().subtract(reading.getOpeningTotalizerLiters());
        reading.setClosingOcrValue(meter.ocrValue());
        reading.setClosingTotalizerLiters(meter.value());
        reading.setClosingImageUrl(meter.imageUrl());
        reading.setClosingExtractionId(meter.extractionId());
        reading.setClosingCapturedAt(Instant.now());
        reading.setConsumedLiters(consumed);
        reading.setCanEdit(false);

        if (meter.ocrValue().compareTo(meter.value()) != 0) {
            reading.setFlaggedInconsistent(true);
            reading.setFlagReason("Closing value differs from OCR extracted value");
            reading.setStatus(ReadingStatus.FLAGGED_INCONSISTENT);
        } else if (!reading.isFlaggedInconsistent()) {
            reading.setStatus(ReadingStatus.CLOSED_LOCKED);
        }

        // Post nozzle consumption to the shared tank once (idempotent against both flag and ledger)
        boolean ledgerAlreadyPosted = ledgerRepository.existsByReferenceIdAndMovementTypeAndTenantIdAndIsDeletedFalse(
                reading.getId(), LedgerMovementType.SHIFT_CONSUMPTION, tenantId);
        if (!reading.isConsumptionPosted() && !ledgerAlreadyPosted) {
            FuelTankEntity tank = tankStockService.post(reading.getTank(), LedgerMovementType.SHIFT_CONSUMPTION,
                    stillInTank(reading, consumed).negate(), reading.getId(),
                    "Shift consumption from " + reading.getDispensingPoint().getName());
            stationTankService.evaluateAndCreateAlertIfNeeded(tank);

            DispensingPointEntity point = reading.getDispensingPoint();
            point.setCurrentTotalizerLiters(meter.value());
            dispensingPointRepository.save(point);
        }
        reading.setConsumptionPosted(true);
        MeterReadingEntity saved = meterReadingRepository.save(reading);
        updateShiftConsumption(saved.getShiftAssignment());
        return mapper.toReadingResponse(saved);
    }

    /** The part of these sales that the tank's last dip or sensor reading does not show yet. */
    private static BigDecimal stillInTank(MeterReadingEntity reading, BigDecimal sold) {
        return TankReconciliationCalculator.soldAfterMeasurement(sold, reading.getOpeningCapturedAt(),
                reading.getClosingCapturedAt(), reading.getTank().getStockMeasuredAt());
    }

    @Override
    @Transactional(readOnly = true)
    public List<MeterReadingResponse> getReadings(UUID stationId) {
        StationEntity station = retailerScopeHelper.resolveAccessibleStation(stationId, null);
        return meterReadingRepository
                .findAllByStationIdAndTenantIdAndIsDeletedFalseOrderByCreatedAtDesc(station.getId(),
                        station.getTenantId())
                .stream().map(mapper::toReadingResponse).toList();
    }

    @Override
    @Transactional(readOnly = true)
    public List<MeterReadingResponse> getMyReadings() {
        return meterReadingRepository
                .findAllBySubmittedByUserIdAndTenantIdAndIsDeletedFalseOrderByCreatedAtDesc(
                        SecurityContextUtils.getUserId(), SecurityContextUtils.getTenantId())
                .stream().map(mapper::toReadingResponse).toList();
    }

    @Override
    @Transactional(readOnly = true)
    public List<CorrectionRequestResponse> getCorrectionRequests(UUID stationId, CorrectionStatus status) {
        StationEntity station = retailerScopeHelper.resolveAccessibleStation(stationId, null);
        List<ReadingCorrectionRequestEntity> list = correctionRepository
                .findAllByStationIdAndTenantIdAndIsDeletedFalseOrderByCreatedAtDesc(station.getId(), station.getTenantId())
                .stream().filter(c -> status == null || c.effectiveStatus() == status).toList();
        return list.stream().map(mapper::toCorrectionResponse).toList();
    }

    @Override
    @Transactional(readOnly = true)
    public List<CorrectionRequestResponse> getMyCorrectionRequests() {
        return correctionRepository.findAllByRequesterUserIdAndTenantIdAndIsDeletedFalseOrderByCreatedAtDesc(
                        SecurityContextUtils.getUserId(), SecurityContextUtils.getTenantId())
                .stream().map(mapper::toCorrectionResponse).toList();
    }

    @Override
    @Transactional(readOnly = true)
    public List<CorrectionRequestResponse> getRetailerCorrectionRequests(CorrectionStatus status) {
        RetailerEntity retailer = retailerScopeHelper.resolveRetailer(null);
        List<UUID> stationIds = stationRepository
                .findAllByRetailerIdAndTenantIdAndIsDeletedFalse(retailer.getId(), retailer.getTenantId()).stream()
                .map(StationEntity::getId)
                .filter(id -> !SecurityContextUtils.isStaff() || id.equals(SecurityContextUtils.getAssignedStationId()))
                .toList();
        return correctionRepository.findAllByStationIdInAndIsDeletedFalseOrderByCreatedAtDesc(stationIds).stream()
                .filter(c -> status == null || c.effectiveStatus() == status)
                .map(mapper::toCorrectionResponse).toList();
    }

    @Override
    @Transactional(readOnly = true)
    public CorrectionRequestResponse getCorrectionRequest(UUID correctionId) {
        ReadingCorrectionRequestEntity correction = correctionRepository
                .findByIdAndTenantIdAndIsDeletedFalse(correctionId, SecurityContextUtils.getTenantId())
                .orElseThrow(() -> new ResourceNotFoundException("Correction request not found"));
        retailerScopeHelper.resolveAccessibleStation(correction.getStation().getId(), null);
        return mapper.toCorrectionResponse(correction);
    }

    @Override
    @Transactional(readOnly = true)
    public List<ReadingEditState> getEditStatus(UUID readingId) {
        MeterReadingEntity reading = meterReadingRepository
                .findByIdAndTenantIdAndIsDeletedFalse(readingId, SecurityContextUtils.getTenantId())
                .filter(r -> r.getSubmittedByUserId().equals(SecurityContextUtils.getUserId()))
                .orElseThrow(() -> new ResourceNotFoundException("Meter reading not found"));
        List<ReadingCorrectionRequestEntity> requests = requestsOf(reading);
        return List.of(mapper.toEditState(reading, ReadingType.OPENING, requests),
                mapper.toEditState(reading, ReadingType.CLOSING, requests));
    }

    @Override
    @Transactional
    public CorrectionRequestResponse requestCorrection(UUID readingId, CreateCorrectionRequest request) {
        String tenantId = SecurityContextUtils.getTenantId();
        UUID userId = SecurityContextUtils.getUserId();

        MeterReadingEntity reading = meterReadingRepository.findByIdForUpdate(readingId, tenantId)
                .orElseThrow(() -> new ResourceNotFoundException("Meter reading not found"));
        retailerScopeHelper.resolveAccessibleStation(reading.getStation().getId(), null);
        if (SecurityContextUtils.isStaff() && !reading.getSubmittedByUserId().equals(userId)) {
            throw new UnauthorizedAccessException("You can only request a correction for your own reading");
        }

        BigDecimal newOpening = changed(request.getProposedOpeningLiters(), reading.getOpeningTotalizerLiters());
        BigDecimal newClosing = changed(request.getProposedClosingLiters(), reading.getClosingTotalizerLiters());
        if (newClosing != null && reading.getClosingTotalizerLiters() == null) {
            throw new BusinessValidationException("There is no closing reading to correct yet");
        }
        if ((newOpening == null) == (newClosing == null)) {
            throw new BusinessValidationException(newOpening == null
                    ? "Propose a value that differs from the current reading"
                    : "Request the opening and closing corrections separately");
        }
        assertOrder(newOpening != null ? newOpening : reading.getOpeningTotalizerLiters(),
                newClosing != null ? newClosing : reading.getClosingTotalizerLiters());
        if (SecurityContextUtils.isStaff() && (request.getEvidenceImageUrl() == null || request.getEvidenceImageUrl().isBlank())) {
            throw new BusinessValidationException("Attach a photo that supports the correction");
        }

        ReadingType type = newClosing != null ? ReadingType.CLOSING : ReadingType.OPENING;
        for (ReadingCorrectionRequestEntity earlier : requestsOf(reading)) {
            if (earlier.isOpen()) {
                throw new BusinessValidationException("This reading already has an open correction request");
            }
            if (earlier.readingType() == type && earlier.getStatus() == CorrectionStatus.APPLIED) {
                throw new BusinessValidationException("This reading was already corrected once and is final");
            }
            if (earlier.getStatus() == CorrectionStatus.APPROVED) {
                earlier.setStatus(CorrectionStatus.EXPIRED);
                correctionRepository.save(earlier);
            }
        }

        String requester = SecurityContextUtils.isStaff()
                ? StaffDutyService.fullName(reading.getShiftAssignment().getStaffProfile().getUser())
                : SecurityContextUtils.getUsername();
        ReadingCorrectionRequestEntity saved = correctionRepository.save(ReadingCorrectionRequestEntity.builder()
                .meterReading(reading)
                .station(reading.getStation())
                .requesterUserId(userId)
                .requesterName(requester)
                .originalOpeningLiters(reading.getOpeningTotalizerLiters())
                .originalClosingLiters(reading.getClosingTotalizerLiters())
                .proposedOpeningLiters(newOpening)
                .proposedClosingLiters(newClosing)
                .reason(request.getReason().trim())
                .evidenceImageUrl(request.getEvidenceImageUrl())
                .status(CorrectionStatus.PENDING)
                .tenantId(tenantId)
                .build());
        notificationService.notifyOwner(reading.getStation(), "Reading correction requested",
                requester + " asked to correct the " + type.name().toLowerCase() + " reading of "
                        + reading.getDispensingPoint().getName() + ".", "/dealer/approvals");
        return mapper.toCorrectionResponse(saved);
    }

    @Override
    @Transactional
    public CorrectionRequestResponse reviewCorrection(UUID correctionId, ReviewCorrectionRequest request) {
        String tenantId = SecurityContextUtils.getTenantId();
        UUID approverId = SecurityContextUtils.getUserId();

        ReadingCorrectionRequestEntity correction = correctionRepository.findByIdForUpdate(correctionId, tenantId)
                .orElseThrow(() -> new ResourceNotFoundException("Correction request not found"));
        retailerScopeHelper.resolveAccessibleStation(correction.getStation().getId(), null);

        if (correction.getRequesterUserId().equals(approverId)) {
            throw new BusinessValidationException("Self-approval of reading correction requests is not permitted");
        }
        if (correction.getStatus() != CorrectionStatus.PENDING) {
            throw new BusinessValidationException("Correction request has already been reviewed");
        }

        boolean approved = Boolean.TRUE.equals(request.getApproved());
        correction.setApproverUserId(approverId);
        correction.setApproverName(SecurityContextUtils.getUsername());
        correction.setReviewNotes(request.getReviewNotes());
        correction.setReviewedAt(Instant.now());
        correction.setStatus(approved ? CorrectionStatus.APPROVED : CorrectionStatus.REJECTED);

        int minutes = request.getEditWindowMinutes() != null && request.getEditWindowMinutes() > 0
                ? request.getEditWindowMinutes() : DEFAULT_EDIT_WINDOW_MINUTES;
        MeterReadingEntity reading = correction.getMeterReading();
        if (approved) {
            Instant expiresAt = Instant.now().plus(minutes, ChronoUnit.MINUTES);
            correction.setEditExpiresAt(expiresAt);
            reading.setCanEdit(true);
            reading.setApprovedEditUserId(correction.getRequesterUserId());
            reading.setEditUsed(false);
            reading.setEditExpiresAt(expiresAt);
            meterReadingRepository.save(reading);
        }
        notificationService.notifyUser(correction.getRequesterUserId(), tenantId,
                "Correction " + (approved ? "approved" : "rejected"),
                reading.getDispensingPoint().getName() + ": " + (approved
                        ? "apply the corrected reading within " + minutes + " minutes."
                        : "the original reading stays as it is."), "/staff/edit-requests");
        return mapper.toCorrectionResponse(correctionRepository.save(correction));
    }

    @Override
    @Transactional
    public MeterReadingResponse applyApprovedRevision(UUID readingId, ReadingRevisionRequest request) {
        String tenantId = SecurityContextUtils.getTenantId();
        UUID currentUserId = SecurityContextUtils.getUserId();
        // The row lock makes two submissions of the same approval run one after the other, so the second one fails.
        MeterReadingEntity reading = meterReadingRepository.findByIdForUpdate(readingId, tenantId)
                .orElseThrow(() -> new ResourceNotFoundException("Meter reading not found"));
        retailerScopeHelper.resolveAccessibleStation(reading.getStation().getId(), null);

        ReadingCorrectionRequestEntity approval = requestsOf(reading).stream()
                .filter(c -> c.effectiveStatus() == CorrectionStatus.APPROVED).findFirst()
                .orElseThrow(() -> new BusinessValidationException("Reading edit window is closed, used, or expired"));
        if (!reading.isCanEdit() || reading.isEditUsed()) {
            throw new BusinessValidationException("Reading edit window is closed, used, or expired");
        }
        if (!approval.getRequesterUserId().equals(currentUserId)) {
            throw new UnauthorizedAccessException("Only the approved requester is authorized to edit this reading");
        }

        ReadingType type = approval.readingType();
        boolean closing = type == ReadingType.CLOSING;
        BigDecimal approvedValue = closing ? approval.getProposedClosingLiters() : approval.getProposedOpeningLiters();
        BigDecimal previousValue = closing ? reading.getClosingTotalizerLiters() : reading.getOpeningTotalizerLiters();
        BigDecimal submitted = closing ? request.getCorrectedClosingLiters() : request.getCorrectedOpeningLiters();
        BigDecimal untouched = closing
                ? changed(request.getCorrectedOpeningLiters(), reading.getOpeningTotalizerLiters())
                : changed(request.getCorrectedClosingLiters(), reading.getClosingTotalizerLiters());
        if (submitted == null || submitted.compareTo(approvedValue) != 0 || untouched != null) {
            throw new BusinessValidationException("Only the approved value (" + approvedValue + " L) can be submitted");
        }

        BigDecimal newOpening = closing ? reading.getOpeningTotalizerLiters() : approvedValue;
        BigDecimal newClosing = closing ? approvedValue : reading.getClosingTotalizerLiters();
        assertOrder(newOpening, newClosing);

        BigDecimal oldConsumed = reading.getConsumedLiters() != null ? reading.getConsumedLiters() : BigDecimal.ZERO;
        reading.setOpeningTotalizerLiters(newOpening);
        if (newClosing != null) {
            reading.setClosingTotalizerLiters(newClosing);
            BigDecimal newConsumed = newClosing.subtract(newOpening);
            reading.setConsumedLiters(newConsumed);
            BigDecimal diff = stillInTank(reading, newConsumed.subtract(oldConsumed));
            if (reading.isConsumptionPosted() && diff.signum() != 0) {
                tankStockService.post(reading.getTank(), LedgerMovementType.CORRECTION_ADJUSTMENT, diff.negate(),
                        reading.getId(), "Compensating adjustment for reading revision #" + (reading.getRevisionNumber() + 1));
            }
        }
        reading.setRevisionNumber(reading.getRevisionNumber() + 1);
        reading.setStatus(newClosing != null ? ReadingStatus.CORRECTED_LOCKED : ReadingStatus.OPENING_CAPTURED);
        reading.setFlaggedInconsistent(false);
        reading.setFlagReason(null);
        reading.setCanEdit(false);
        reading.setApprovedEditUserId(null);
        reading.setEditUsed(true);
        MeterReadingEntity saved = meterReadingRepository.save(reading);

        if (closing) {
            meterReadingRepository
                    .findTopByDispensingPointIdAndClosingTotalizerLitersIsNotNullAndTenantIdAndIsDeletedFalseOrderByClosingCapturedAtDesc(
                            saved.getDispensingPoint().getId(), tenantId)
                    .filter(latest -> latest.getId().equals(saved.getId()))
                    .ifPresent(latest -> {
                        saved.getDispensingPoint().setCurrentTotalizerLiters(newClosing);
                        dispensingPointRepository.save(saved.getDispensingPoint());
                    });
        }

        Instant now = Instant.now();
        approval.setStatus(CorrectionStatus.APPLIED);
        approval.setAppliedOpeningLiters(newOpening);
        approval.setAppliedClosingLiters(newClosing);
        approval.setAppliedAt(now);
        correctionRepository.save(approval);
        revisionRepository.save(MeterReadingRevisionEntity.builder()
                .meterReading(saved).correctionRequestId(approval.getId()).revisionNumber(saved.getRevisionNumber())
                .readingType(type).previousValue(previousValue).correctedValue(approvedValue)
                .reason(approval.getReason()).appliedByUserId(currentUserId).approvedByUserId(approval.getApproverUserId())
                .appliedAt(now).tenantId(tenantId).build());

        updateShiftConsumption(saved.getShiftAssignment());
        shiftPaymentService.recalculate(saved.getShiftAssignment());
        dailySalesService.recalculateIfPresent(saved.getStation().getId(), saved.getBusinessDate());
        handoverResolutionHelper.syncHandoversAfterReadingRevision(saved, Optional.of(approval));
        return mapper.toReadingResponse(saved);
    }

    private List<ReadingCorrectionRequestEntity> requestsOf(MeterReadingEntity reading) {
        return correctionRepository.findAllByMeterReadingIdInAndIsDeletedFalseOrderByCreatedAtDesc(List.of(reading.getId()));
    }

    private void updateShiftConsumption(ShiftAssignmentEntity shift) {
        shift.setProvisionalConsumptionLiters(meterReadingRepository
                .findAllByShiftAssignmentIdAndTenantIdAndIsDeletedFalse(shift.getId(), shift.getTenantId()).stream()
                .map(MeterReadingEntity::getConsumedLiters).filter(Objects::nonNull)
                .reduce(BigDecimal.ZERO, BigDecimal::add));
        shiftAssignmentRepository.save(shift);
    }

    /** The proposed value, or null when it is missing or the same as the current one. */
    private static BigDecimal changed(BigDecimal proposed, BigDecimal current) {
        return proposed == null || (current != null && proposed.compareTo(current) == 0) ? null : proposed;
    }

    private static void assertOrder(BigDecimal opening, BigDecimal closing) {
        if (closing != null && closing.compareTo(opening) < 0) {
            throw new BusinessValidationException("Closing reading cannot be less than opening reading");
        }
    }
}
