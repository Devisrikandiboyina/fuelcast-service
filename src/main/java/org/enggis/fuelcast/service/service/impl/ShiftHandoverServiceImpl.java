package org.enggis.fuelcast.service.service.impl;

import lombok.RequiredArgsConstructor;
import org.enggis.fuelcast.service.context.SecurityContextUtils;
import org.enggis.fuelcast.service.dto.request.*;
import org.enggis.fuelcast.service.dto.response.ShiftHandoverResponse;
import org.enggis.fuelcast.service.entity.*;
import org.enggis.fuelcast.service.enums.HandoverStatus;
import org.enggis.fuelcast.service.enums.ShiftStatus;
import org.enggis.fuelcast.service.exception.BusinessValidationException;
import org.enggis.fuelcast.service.exception.ResourceNotFoundException;
import org.enggis.fuelcast.service.exception.UnauthorizedAccessException;
import org.enggis.fuelcast.service.repository.*;
import org.enggis.fuelcast.service.service.MeterReadingService;
import org.enggis.fuelcast.service.service.ShiftHandoverService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class ShiftHandoverServiceImpl implements ShiftHandoverService {

    private final RetailerScopeHelper retailerScopeHelper;
    private final ShiftHandoverRepository shiftHandoverRepository;
    private final ShiftHandoverResolutionHelper resolutionHelper;
    private final ShiftAssignmentRepository shiftAssignmentRepository;
    private final DispensingPointRepository dispensingPointRepository;
    private final MeterReadingRepository meterReadingRepository;
    private final MeterReadingService meterReadingService;

    @Override
    @Transactional
    public ShiftHandoverResponse initiateHandover(InitiateHandoverRequest request) {
        String tenantId = SecurityContextUtils.getTenantId();
        UUID currentUserId = SecurityContextUtils.getUserId();

        ShiftAssignmentEntity outgoingShift = loadShift(request.getOutgoingShiftAssignmentId(), tenantId, "Outgoing");
        ShiftAssignmentEntity incomingShift = loadShift(request.getIncomingShiftAssignmentId(), tenantId, "Incoming");
        StationEntity station = retailerScopeHelper.resolveAccessibleStation(outgoingShift.getStation().getId(), null);

        DispensingPointEntity point = dispensingPointRepository
                .findByIdAndStationIdAndTenantIdAndIsDeletedFalse(request.getDispensingPointId(), station.getId(), tenantId)
                .orElseThrow(() -> new ResourceNotFoundException("Dispensing point not found for this station"));

        validateShiftPairAndPoint(outgoingShift, incomingShift, station, point);

        if (SecurityContextUtils.isStaff()
                && !outgoingShift.getStaffProfile().getUser().getId().equals(currentUserId)
                && !incomingShift.getStaffProfile().getUser().getId().equals(currentUserId)) {
            throw new UnauthorizedAccessException("Staff can only initiate handovers involving their own shift");
        }

        if (shiftHandoverRepository
                .findByOutgoingShiftIdAndIncomingShiftIdAndDispensingPointIdAndTenantIdAndIsDeletedFalse(
                        outgoingShift.getId(), incomingShift.getId(), point.getId(), tenantId)
                .isPresent()) {
            throw new BusinessValidationException("Shift handover already exists for this nozzle and shift pair");
        }

        ShiftHandoverEntity saved = shiftHandoverRepository.save(buildNewHandover(
                station, point, outgoingShift, incomingShift, request.getNotes(), tenantId));
        return toResponse(saved);
    }

    @Override
    @Transactional
    public ShiftHandoverResponse submitOutgoingReading(UUID handoverId, HandoverOutgoingReadingRequest request) {
        String tenantId = SecurityContextUtils.getTenantId();
        UUID currentUserId = SecurityContextUtils.getUserId();

        UUID targetId = handoverId != null ? handoverId : request.getHandoverId();
        ShiftHandoverEntity handover = resolveOrCreateHandover(
                targetId,
                request.getOutgoingShiftAssignmentId(),
                request.getIncomingShiftAssignmentId(),
                request.getDispensingPointId(),
                request.getNotes(),
                tenantId);

        if (handover.getStatus() == HandoverStatus.COMPLETED || handover.getStatus() == HandoverStatus.RESOLVED) {
            throw new BusinessValidationException("Handover is already " + handover.getStatus());
        }
        if (handover.getOutgoingClosingLiters() != null) {
            throw new BusinessValidationException(
                    "Outgoing closing reading already submitted for this handover; use the reading correction workflow to edit");
        }

        if (SecurityContextUtils.isStaff()
                && !handover.getOutgoingStaff().getUser().getId().equals(currentUserId)) {
            throw new UnauthorizedAccessException("Only the outgoing staff member can submit the closing handover reading");
        }

        ShiftAssignmentEntity outgoingShift = handover.getOutgoingShift();
        DispensingPointEntity point = handover.getDispensingPoint();

        MeterReadingEntity outgoingReading = meterReadingRepository
                .findByShiftAssignmentIdAndDispensingPointIdAndTenantIdAndIsDeletedFalse(
                        outgoingShift.getId(), point.getId(), tenantId)
                .orElseThrow(() -> new BusinessValidationException(
                        "Opening reading must be captured for outgoing shift before submitting closing handover reading"));

        if (outgoingReading.getClosingTotalizerLiters() == null) {
            ClosingReadingRequest closingReq = new ClosingReadingRequest();
            closingReq.setReadingId(outgoingReading.getId());
            closingReq.setOcrDetectedValue(request.getOcrDetectedValue());
            closingReq.setClosingTotalizerLiters(request.getClosingTotalizerLiters());
            closingReq.setImageUrl(request.getImageUrl());
            meterReadingService.captureClosingReading(closingReq);
            outgoingReading = meterReadingRepository
                    .findByIdAndTenantIdAndIsDeletedFalse(outgoingReading.getId(), tenantId)
                    .orElseThrow();
        } else if (outgoingReading.getClosingTotalizerLiters().compareTo(request.getClosingTotalizerLiters()) != 0) {
            throw new BusinessValidationException(
                    "Closing reading is already locked at " + outgoingReading.getClosingTotalizerLiters()
                            + "; request a correction to edit");
        }

        Instant now = Instant.now();
        handover.setOutgoingReading(outgoingReading);
        handover.setOutgoingOcrValue(request.getOcrDetectedValue());
        handover.setOutgoingClosingLiters(request.getClosingTotalizerLiters());
        handover.setOutgoingImageUrl(request.getImageUrl());
        handover.setOutgoingSubmittedAt(now);
        if (request.getNotes() != null && !request.getNotes().isBlank()) {
            handover.setNotes(request.getNotes().trim());
        }
        if (Boolean.TRUE.equals(request.getConfirm())) {
            handover.setOutgoingConfirmed(true);
            handover.setOutgoingConfirmedAt(now);
        }

        resolutionHelper.evaluateReadings(handover);
        return toResponse(shiftHandoverRepository.save(handover));
    }

    @Override
    @Transactional
    public ShiftHandoverResponse submitIncomingReading(UUID handoverId, HandoverIncomingReadingRequest request) {
        String tenantId = SecurityContextUtils.getTenantId();
        UUID currentUserId = SecurityContextUtils.getUserId();

        UUID targetId = handoverId != null ? handoverId : request.getHandoverId();
        ShiftHandoverEntity handover = resolveOrCreateHandover(
                targetId,
                request.getOutgoingShiftAssignmentId(),
                request.getIncomingShiftAssignmentId(),
                request.getDispensingPointId(),
                request.getNotes(),
                tenantId);

        if (handover.getStatus() == HandoverStatus.COMPLETED || handover.getStatus() == HandoverStatus.RESOLVED) {
            throw new BusinessValidationException("Handover is already " + handover.getStatus());
        }
        if (handover.getIncomingOpeningLiters() != null) {
            throw new BusinessValidationException(
                    "Incoming opening reading already submitted for this handover; use the reading correction workflow to edit");
        }

        if (SecurityContextUtils.isStaff()
                && !handover.getIncomingStaff().getUser().getId().equals(currentUserId)) {
            throw new UnauthorizedAccessException("Only the incoming staff member can submit the opening handover reading");
        }

        ShiftAssignmentEntity incomingShift = handover.getIncomingShift();
        DispensingPointEntity point = handover.getDispensingPoint();

        MeterReadingEntity incomingReading = meterReadingRepository
                .findByShiftAssignmentIdAndDispensingPointIdAndTenantIdAndIsDeletedFalse(
                        incomingShift.getId(), point.getId(), tenantId)
                .orElse(null);

        if (incomingReading == null) {
            OpeningReadingRequest openingReq = new OpeningReadingRequest();
            openingReq.setShiftAssignmentId(incomingShift.getId());
            openingReq.setDispensingPointId(point.getId());
            openingReq.setOcrDetectedValue(request.getOcrDetectedValue());
            openingReq.setOpeningTotalizerLiters(request.getOpeningTotalizerLiters());
            openingReq.setImageUrl(request.getImageUrl());
            var created = meterReadingService.captureOpeningReading(openingReq);
            incomingReading = meterReadingRepository
                    .findByIdAndTenantIdAndIsDeletedFalse(created.getId(), tenantId)
                    .orElseThrow();
        } else if (incomingReading.getOpeningTotalizerLiters().compareTo(request.getOpeningTotalizerLiters()) != 0) {
            throw new BusinessValidationException(
                    "Opening reading is already captured at " + incomingReading.getOpeningTotalizerLiters()
                            + "; request a correction to edit");
        }

        Instant now = Instant.now();
        handover.setIncomingReading(incomingReading);
        handover.setIncomingOcrValue(request.getOcrDetectedValue());
        handover.setIncomingOpeningLiters(request.getOpeningTotalizerLiters());
        handover.setIncomingImageUrl(request.getImageUrl());
        handover.setIncomingSubmittedAt(now);
        if (request.getNotes() != null && !request.getNotes().isBlank()) {
            handover.setNotes(request.getNotes().trim());
        }
        if (Boolean.TRUE.equals(request.getConfirm())) {
            handover.setIncomingConfirmed(true);
            handover.setIncomingConfirmedAt(now);
        }

        resolutionHelper.evaluateReadings(handover);
        return toResponse(shiftHandoverRepository.save(handover));
    }

    @Override
    @Transactional
    public ShiftHandoverResponse confirmHandover(UUID handoverId, ConfirmHandoverRequest request) {
        String tenantId = SecurityContextUtils.getTenantId();
        UUID currentUserId = SecurityContextUtils.getUserId();

        ShiftHandoverEntity handover = shiftHandoverRepository
                .findByIdAndTenantIdAndIsDeletedFalse(handoverId, tenantId)
                .orElseThrow(() -> new ResourceNotFoundException("Shift handover not found"));

        retailerScopeHelper.resolveAccessibleStation(handover.getStation().getId(), null);

        if (handover.getStatus() == HandoverStatus.DISCREPANCY) {
            throw new BusinessValidationException(
                    "Cannot confirm handover while readings have an unresolved discrepancy; resolve via reading correction workflow");
        }
        if (handover.getStatus() == HandoverStatus.COMPLETED || handover.getStatus() == HandoverStatus.RESOLVED) {
            throw new BusinessValidationException("Handover is already " + handover.getStatus());
        }

        String requestedParty = request != null && request.getParty() != null && !request.getParty().isBlank()
                ? request.getParty().trim().toUpperCase()
                : null;

        boolean isOutgoingUser = handover.getOutgoingStaff().getUser().getId().equals(currentUserId);
        boolean isIncomingUser = handover.getIncomingStaff().getUser().getId().equals(currentUserId);

        if (SecurityContextUtils.isStaff() && !isOutgoingUser && !isIncomingUser) {
            throw new UnauthorizedAccessException("Only outgoing or incoming staff can confirm this handover");
        }

        String resolvedParty = resolvePartyToConfirm(handover, requestedParty, isOutgoingUser, isIncomingUser);
        Instant now = Instant.now();

        if ("OUTGOING".equals(resolvedParty)) {
            if (handover.getOutgoingClosingLiters() == null) {
                throw new BusinessValidationException("Outgoing closing reading must be submitted before confirmation");
            }
            handover.setOutgoingConfirmed(true);
            handover.setOutgoingConfirmedAt(now);
        } else {
            if (handover.getIncomingOpeningLiters() == null) {
                throw new BusinessValidationException("Incoming opening reading must be submitted before confirmation");
            }
            handover.setIncomingConfirmed(true);
            handover.setIncomingConfirmedAt(now);
        }

        if (request != null && request.getNotes() != null && !request.getNotes().isBlank()) {
            handover.setNotes(request.getNotes().trim());
        }

        resolutionHelper.evaluateReadings(handover);
        return toResponse(shiftHandoverRepository.save(handover));
    }

    @Override
    @Transactional
    public ShiftHandoverResponse resolveDiscrepancy(UUID handoverId, ResolveHandoverDiscrepancyRequest request) {
        String tenantId = SecurityContextUtils.getTenantId();
        ShiftHandoverEntity handover = shiftHandoverRepository
                .findByIdAndTenantIdAndIsDeletedFalse(handoverId, tenantId)
                .orElseThrow(() -> new ResourceNotFoundException("Shift handover not found"));

        retailerScopeHelper.resolveAccessibleStation(handover.getStation().getId(), null);

        if (handover.getStatus() != HandoverStatus.DISCREPANCY && handover.getStatus() != HandoverStatus.RESOLVED) {
            throw new BusinessValidationException("Only handovers in DISCREPANCY status can be resolved");
        }

        // Sync snapshots from underlying readings in case corrections were applied
        if (handover.getOutgoingReading() != null) {
            handover.setOutgoingClosingLiters(handover.getOutgoingReading().getClosingTotalizerLiters());
        }
        if (handover.getIncomingReading() != null) {
            handover.setIncomingOpeningLiters(handover.getIncomingReading().getOpeningTotalizerLiters());
        }

        if (handover.getOutgoingClosingLiters() == null || handover.getIncomingOpeningLiters() == null) {
            throw new BusinessValidationException("Both outgoing closing and incoming opening readings are required");
        }

        BigDecimal diff = handover.getIncomingOpeningLiters().subtract(handover.getOutgoingClosingLiters());
        if (diff.compareTo(BigDecimal.ZERO) != 0) {
            throw new BusinessValidationException(
                    "Readings still mismatch (" + handover.getOutgoingClosingLiters() + " L vs "
                            + handover.getIncomingOpeningLiters()
                            + " L); resolve the incorrect reading via the reading correction request and approval workflow first");
        }

        handover.setDiscrepancyLiters(BigDecimal.ZERO);
        handover.setDiscrepancyReason(null);
        handover.setStatus(HandoverStatus.RESOLVED);
        handover.setResolvedByUserId(SecurityContextUtils.getUserId());
        handover.setResolvedByName(SecurityContextUtils.getUsername());
        handover.setResolvedAt(Instant.now());
        if (request != null && request.getResolutionNotes() != null && !request.getResolutionNotes().isBlank()) {
            handover.setResolutionNotes(request.getResolutionNotes().trim());
        } else if (handover.getResolutionNotes() == null) {
            handover.setResolutionNotes("Discrepancy reviewed and resolved");
        }

        resolutionHelper.clearHandoverMismatchFlags(handover);
        resolutionHelper.resolveLinkedAlert(handover.getAlertId());
        ShiftHandoverEntity saved = shiftHandoverRepository.saveAndFlush(handover);
        resolutionHelper.completeOutgoingShift(saved);
        resolutionHelper.evaluateAffectedDates(saved);
        return toResponse(saved);
    }

    @Override
    @Transactional(readOnly = true)
    public ShiftHandoverResponse getHandover(UUID handoverId) {
        ShiftHandoverEntity handover = shiftHandoverRepository
                .findByIdAndTenantIdAndIsDeletedFalse(handoverId, SecurityContextUtils.getTenantId())
                .orElseThrow(() -> new ResourceNotFoundException("Shift handover not found"));

        retailerScopeHelper.resolveAccessibleStation(handover.getStation().getId(), null);
        if (SecurityContextUtils.isStaff()
                && !SecurityContextUtils.hasPermission("READING_CORRECTION:APPROVE")
                && !handover.getOutgoingStaff().getUser().getId().equals(SecurityContextUtils.getUserId())
                && !handover.getIncomingStaff().getUser().getId().equals(SecurityContextUtils.getUserId())) {
            throw new UnauthorizedAccessException("Staff can only view their own shift handovers");
        }
        return toResponse(handover);
    }

    @Override
    @Transactional(readOnly = true)
    public List<ShiftHandoverResponse> getMyHandovers() {
        return shiftHandoverRepository
                .findAllForStaffUser(SecurityContextUtils.getUserId(), SecurityContextUtils.getTenantId())
                .stream()
                .map(this::toResponse)
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public List<ShiftHandoverResponse> getAwaitingMyVerification() {
        return shiftHandoverRepository
                .findAllForStaffUser(SecurityContextUtils.getUserId(), SecurityContextUtils.getTenantId()).stream()
                .filter(h -> h.getStatus() == HandoverStatus.PENDING && h.isOutgoingConfirmed() && !h.isIncomingConfirmed()
                        && h.getIncomingStaff().getUser().getId().equals(SecurityContextUtils.getUserId()))
                .map(this::toResponse)
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public List<ShiftHandoverResponse> getStationHandovers(
            UUID stationId, HandoverStatus status, LocalDate date, UUID dispensingPointId, Boolean overnightOnly) {
        StationEntity station = retailerScopeHelper.resolveAccessibleStation(stationId, null);
        String tenantId = station.getTenantId();
        List<ShiftHandoverEntity> list = status != null
                ? shiftHandoverRepository.findAllByStationIdAndStatusAndTenantIdAndIsDeletedFalseOrderByCreatedAtDesc(
                        station.getId(), status, tenantId)
                : shiftHandoverRepository.findAllByStationIdAndTenantIdAndIsDeletedFalseOrderByCreatedAtDesc(
                        station.getId(), tenantId);

        return list.stream()
                .filter(h -> date == null
                        || date.equals(h.getBusinessDate())
                        || date.equals(h.getIncomingBusinessDate()))
                .filter(h -> dispensingPointId == null
                        || h.getDispensingPoint().getId().equals(dispensingPointId))
                .filter(h -> overnightOnly == null || h.isOvernightHandover() == overnightOnly)
                .map(this::toResponse)
                .toList();
    }

    private ShiftHandoverEntity resolveOrCreateHandover(
            UUID handoverId,
            UUID outgoingShiftId,
            UUID incomingShiftId,
            UUID dispensingPointId,
            String notes,
            String tenantId) {
        if (handoverId != null) {
            ShiftHandoverEntity existing = shiftHandoverRepository
                    .findByIdAndTenantIdAndIsDeletedFalse(handoverId, tenantId)
                    .orElseThrow(() -> new ResourceNotFoundException("Shift handover not found"));
            retailerScopeHelper.resolveAccessibleStation(existing.getStation().getId(), null);
            return existing;
        }
        if (outgoingShiftId == null || incomingShiftId == null || dispensingPointId == null) {
            throw new BusinessValidationException(
                    "Either handoverId or (outgoingShiftAssignmentId, incomingShiftAssignmentId, dispensingPointId) is required");
        }

        ShiftAssignmentEntity outgoingShift = loadShift(outgoingShiftId, tenantId, "Outgoing");
        ShiftAssignmentEntity incomingShift = loadShift(incomingShiftId, tenantId, "Incoming");
        StationEntity station = retailerScopeHelper.resolveAccessibleStation(outgoingShift.getStation().getId(), null);
        DispensingPointEntity point = dispensingPointRepository
                .findByIdAndStationIdAndTenantIdAndIsDeletedFalse(dispensingPointId, station.getId(), tenantId)
                .orElseThrow(() -> new ResourceNotFoundException("Dispensing point not found for this station"));

        validateShiftPairAndPoint(outgoingShift, incomingShift, station, point);

        return shiftHandoverRepository
                .findByOutgoingShiftIdAndIncomingShiftIdAndDispensingPointIdAndTenantIdAndIsDeletedFalse(
                        outgoingShift.getId(), incomingShift.getId(), point.getId(), tenantId)
                .orElseGet(() -> shiftHandoverRepository.save(
                        buildNewHandover(station, point, outgoingShift, incomingShift, notes, tenantId)));
    }

    private ShiftAssignmentEntity loadShift(UUID shiftId, String tenantId, String label) {
        return shiftAssignmentRepository.findByIdAndTenantIdAndIsDeletedFalse(shiftId, tenantId)
                .orElseThrow(() -> new ResourceNotFoundException(label + " shift assignment not found"));
    }

    private void validateShiftPairAndPoint(
            ShiftAssignmentEntity outgoingShift,
            ShiftAssignmentEntity incomingShift,
            StationEntity station,
            DispensingPointEntity point) {
        if (outgoingShift.getId().equals(incomingShift.getId())) {
            throw new BusinessValidationException("Outgoing and incoming shift assignments must be different");
        }
        if (!incomingShift.getStation().getId().equals(station.getId())) {
            throw new BusinessValidationException("Outgoing and incoming shifts must belong to the same station");
        }
        if (outgoingShift.getStatus() == ShiftStatus.CANCELLED || incomingShift.getStatus() == ShiftStatus.CANCELLED) {
            throw new BusinessValidationException("Cancelled shift assignments cannot participate in a handover");
        }
        if (incomingShift.getScheduledStartAt().isBefore(outgoingShift.getScheduledStartAt())) {
            throw new BusinessValidationException("Incoming shift cannot be scheduled before outgoing shift");
        }
        if (!point.isActive()) {
            throw new BusinessValidationException("Dispensing point is inactive");
        }
    }

    private ShiftHandoverEntity buildNewHandover(
            StationEntity station,
            DispensingPointEntity point,
            ShiftAssignmentEntity outgoingShift,
            ShiftAssignmentEntity incomingShift,
            String notes,
            String tenantId) {
        boolean overnight = outgoingShift.getShiftConfig().isOvernight()
                || incomingShift.getShiftConfig().isOvernight()
                || !outgoingShift.getShiftDate().equals(incomingShift.getShiftDate());

        return ShiftHandoverEntity.builder()
                .station(station)
                .dispensingPoint(point)
                .outgoingShift(outgoingShift)
                .incomingShift(incomingShift)
                .outgoingStaff(outgoingShift.getStaffProfile())
                .incomingStaff(incomingShift.getStaffProfile())
                .businessDate(outgoingShift.getShiftDate())
                .incomingBusinessDate(incomingShift.getShiftDate())
                .overnightHandover(overnight)
                .status(HandoverStatus.PENDING)
                .notes(notes != null && !notes.isBlank() ? notes.trim() : null)
                .tenantId(tenantId)
                .build();
    }

    private String resolvePartyToConfirm(
            ShiftHandoverEntity handover,
            String requestedParty,
            boolean isOutgoingUser,
            boolean isIncomingUser) {
        if (requestedParty != null) {
            if (!"OUTGOING".equals(requestedParty) && !"INCOMING".equals(requestedParty)) {
                throw new BusinessValidationException("party must be OUTGOING or INCOMING");
            }
            if (SecurityContextUtils.isStaff()) {
                if ("OUTGOING".equals(requestedParty) && !isOutgoingUser) {
                    throw new UnauthorizedAccessException("Only outgoing staff can confirm outgoing side");
                }
                if ("INCOMING".equals(requestedParty) && !isIncomingUser) {
                    throw new UnauthorizedAccessException("Only incoming staff can confirm incoming side");
                }
            }
            return requestedParty;
        }

        if (isOutgoingUser && !isIncomingUser) {
            return "OUTGOING";
        }
        if (isIncomingUser && !isOutgoingUser) {
            return "INCOMING";
        }
        if (!handover.isOutgoingConfirmed() && handover.getOutgoingClosingLiters() != null) {
            return "OUTGOING";
        }
        if (!handover.isIncomingConfirmed() && handover.getIncomingOpeningLiters() != null) {
            return "INCOMING";
        }
        throw new BusinessValidationException("Specify party (OUTGOING or INCOMING) to confirm handover");
    }

    private ShiftHandoverResponse toResponse(ShiftHandoverEntity h) {
        return ShiftHandoverResponse.builder()
                .id(h.getId())
                .stationId(h.getStation().getId())
                .stationName(h.getStation().getName())
                .dispensingPointId(h.getDispensingPoint().getId())
                .dispensingPointCode(h.getDispensingPoint().getPointCode())
                .dispensingPointName(h.getDispensingPoint().getName())
                .fuelType(h.getDispensingPoint().getFuelType())
                .pumpName(h.getDispensingPoint().getDispensingUnitName())
                .outgoingOpeningLiters(h.getOutgoingReading() != null ? h.getOutgoingReading().getOpeningTotalizerLiters() : null)
                .outgoingDispensedLiters(h.getOutgoingReading() != null ? h.getOutgoingReading().getConsumedLiters() : null)
                .outgoingShiftAssignmentId(h.getOutgoingShift().getId())
                .outgoingShiftName(h.getOutgoingShift().getShiftConfig().getName())
                .outgoingShiftType(h.getOutgoingShift().getShiftConfig().getShiftType())
                .outgoingBusinessDate(h.getBusinessDate())
                .incomingShiftAssignmentId(h.getIncomingShift().getId())
                .incomingShiftName(h.getIncomingShift().getShiftConfig().getName())
                .incomingShiftType(h.getIncomingShift().getShiftConfig().getShiftType())
                .incomingBusinessDate(h.getIncomingBusinessDate())
                .overnightHandover(h.isOvernightHandover())
                .outgoingStaffProfileId(h.getOutgoingStaff().getId())
                .outgoingStaffUserId(h.getOutgoingStaff().getUser().getId())
                .outgoingStaffName(fullName(h.getOutgoingStaff().getUser()))
                .outgoingEmployeeCode(h.getOutgoingStaff().getEmployeeCode())
                .incomingStaffProfileId(h.getIncomingStaff().getId())
                .incomingStaffUserId(h.getIncomingStaff().getUser().getId())
                .incomingStaffName(fullName(h.getIncomingStaff().getUser()))
                .incomingEmployeeCode(h.getIncomingStaff().getEmployeeCode())
                .outgoingReadingId(h.getOutgoingReading() != null ? h.getOutgoingReading().getId() : null)
                .outgoingOcrValue(h.getOutgoingOcrValue())
                .outgoingClosingLiters(h.getOutgoingClosingLiters())
                .outgoingImageUrl(h.getOutgoingImageUrl())
                .outgoingSubmittedAt(h.getOutgoingSubmittedAt())
                .outgoingConfirmed(h.isOutgoingConfirmed())
                .outgoingConfirmedAt(h.getOutgoingConfirmedAt())
                .incomingReadingId(h.getIncomingReading() != null ? h.getIncomingReading().getId() : null)
                .incomingOcrValue(h.getIncomingOcrValue())
                .incomingOpeningLiters(h.getIncomingOpeningLiters())
                .incomingImageUrl(h.getIncomingImageUrl())
                .incomingSubmittedAt(h.getIncomingSubmittedAt())
                .incomingConfirmed(h.isIncomingConfirmed())
                .incomingConfirmedAt(h.getIncomingConfirmedAt())
                .discrepancyLiters(h.getDiscrepancyLiters())
                .status(h.getStatus())
                .discrepancyReason(h.getDiscrepancyReason())
                .discrepancyRaisedAt(h.getDiscrepancyRaisedAt())
                .alertId(h.getAlertId())
                .resolutionNotes(h.getResolutionNotes())
                .resolvedByUserId(h.getResolvedByUserId())
                .resolvedByName(h.getResolvedByName())
                .resolvedAt(h.getResolvedAt())
                .completedAt(h.getCompletedAt())
                .notes(h.getNotes())
                .createdAt(h.getCreatedAt())
                .build();
    }

    private String fullName(UserEntity u) {
        return ((u.getFirstName() != null ? u.getFirstName() : "") + " "
                + (u.getLastName() != null ? u.getLastName() : "")).trim();
    }
}

