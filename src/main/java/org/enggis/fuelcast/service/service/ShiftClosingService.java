package org.enggis.fuelcast.service.service;

import org.enggis.fuelcast.service.dto.request.OpeningReadingRequest;
import lombok.RequiredArgsConstructor;
import org.enggis.fuelcast.service.context.SecurityContextUtils;
import org.enggis.fuelcast.service.dto.request.PaymentCollectionRequest;
import org.enggis.fuelcast.service.dto.request.SubmitHandoverRequest;
import org.enggis.fuelcast.service.dto.request.VerifyHandoverRequest;
import org.enggis.fuelcast.service.dto.response.ShiftHandoverResponse;
import org.enggis.fuelcast.service.entity.MeterReadingEntity;
import org.enggis.fuelcast.service.entity.ShiftAssignmentEntity;
import org.enggis.fuelcast.service.entity.ShiftHandoverEntity;
import org.enggis.fuelcast.service.entity.ShiftPaymentCollectionEntity;
import org.enggis.fuelcast.service.entity.StaffProfileEntity;
import org.enggis.fuelcast.service.enums.HandoverAction;
import org.enggis.fuelcast.service.enums.HandoverStatus;
import org.enggis.fuelcast.service.enums.ShiftStatus;
import org.enggis.fuelcast.service.exception.BusinessValidationException;
import org.enggis.fuelcast.service.exception.ResourceNotFoundException;
import org.enggis.fuelcast.service.repository.MeterReadingRepository;
import org.enggis.fuelcast.service.repository.ShiftAssignmentRepository;
import org.enggis.fuelcast.service.repository.ShiftHandoverRepository;
import org.enggis.fuelcast.service.repository.StationRepository;
import org.enggis.fuelcast.service.service.impl.ShiftHandoverResolutionHelper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

/** Ends a duty: payment, handover to the next person, and their verification. */
@Service
@RequiredArgsConstructor
public class ShiftClosingService {

    private final StationRepository stationRepository;
    private final ShiftAssignmentRepository assignmentRepository;
    private final MeterReadingRepository readingRepository;
    private final ShiftHandoverRepository handoverRepository;
    private final ShiftHandoverResolutionHelper handoverHelper;
    private final ShiftHandoverService shiftHandoverService;
    private final ShiftPaymentService paymentService;
    private final StaffDutyService staffDutyService;
    private final MeterReadingService meterReadingService;
    private final OcrService ocrService;
    private final NotificationService notificationService;

    /** Keeps the collection while the shift is still open; submitting the handover saves the final figures. */
    @Transactional
    public void savePayment(UUID assignmentId, PaymentCollectionRequest request) {
        paymentService.save(openDuty(assignmentId), request);
    }

    /** One action for the whole duty: either every nozzle is handed over with the payment, or nothing changes. */
    @Transactional
    public void submitHandover(SubmitHandoverRequest request) {
        List<ShiftAssignmentEntity> duty = openDuty(request.getShiftAssignmentId());
        Map<UUID, MeterReadingEntity> readings = readingRepository
                .findAllByShiftAssignmentIdInAndIsDeletedFalse(duty.stream().map(ShiftAssignmentEntity::getId).toList()).stream()
                .collect(Collectors.toMap(r -> r.getShiftAssignment().getId(), Function.identity()));
        String missing = duty.stream()
                .filter(a -> readings.get(a.getId()) == null || readings.get(a.getId()).getClosingTotalizerLiters() == null)
                .map(a -> a.getDispensingPoint().getName()).collect(Collectors.joining(", "));
        if (!missing.isEmpty()) {
            throw new BusinessValidationException("Capture the closing reading first for: " + missing);
        }

        ShiftPaymentCollectionEntity payment = paymentService.save(duty, request.getPayment());
        Instant now = Instant.now();
        List<String> withoutSuccessor = new ArrayList<>();
        Set<StaffProfileEntity> incoming = new LinkedHashSet<>();
        for (ShiftAssignmentEntity assignment : duty) {
            assignment.setStatus(ShiftStatus.HANDOVER_PENDING);
            assignment.setActualEndAt(now);
            assignmentRepository.save(assignment);
            staffDutyService.findNext(assignment).ifPresentOrElse(next -> {
                handoverHelper.openHandover(assignment, next, readings.get(assignment.getId()));
                incoming.add(next.getStaffProfile());
            }, () -> withoutSuccessor.add(assignment.getDispensingPoint().getName()));
        }

        ShiftAssignmentEntity any = duty.getFirst();
        String who = StaffDutyService.fullName(any.getStaffProfile().getUser());
        String shift = any.getShiftConfig().getName();
        incoming.forEach(staff -> notificationService.notifyStaff(staff, "Handover waiting for you",
                who + " closed the " + shift + ". Check the readings and accept the handover.", "/staff/handover"));
        notificationService.notifyOwner(any.getStation(), "Shift handover submitted",
                who + " closed the " + shift + ". " + paymentSummary(payment), "/dealer/handovers");
        if (!withoutSuccessor.isEmpty()) {
            notificationService.notifyOwner(any.getStation(), "No incoming staff for a handover",
                    "Nobody is rostered next on " + String.join(", ", withoutSuccessor)
                            + ". Assign the next person in the Duty Roster, or mark the duty completed there.",
                    "/dealer/staff?tab=roster");
        }
    }

    @Transactional
    public ShiftHandoverResponse verify(UUID handoverId, VerifyHandoverRequest request) {
        ShiftHandoverEntity handover = handoverRepository
                .findByIdForUpdate(handoverId, SecurityContextUtils.getTenantId())
                .filter(h -> h.getIncomingStaff().getUser().getId().equals(SecurityContextUtils.getUserId()))
                .orElseThrow(() -> new ResourceNotFoundException("Shift handover not found"));
        if (handover.getStatus() != HandoverStatus.PENDING || !handover.isOutgoingConfirmed()) {
            throw new BusinessValidationException("This handover is not waiting for your verification");
        }
        if (request.getAction() == HandoverAction.ACCEPT) {
            acceptAll(handover);
        } else {
            reportDiscrepancy(handover, request);
        }
        return shiftHandoverService.getHandover(handoverId);
    }

    /** Accepting covers every nozzle the same person handed over in that shift and that is still pending. */
    private void acceptAll(ShiftHandoverEntity handover) {
        List<UUID> dutyIds = paymentService.dutyOf(handover.getOutgoingShift()).stream()
                .map(ShiftAssignmentEntity::getId).toList();
        handoverRepository.findAllByOutgoingShiftIdInAndIsDeletedFalse(dutyIds).stream()
                .filter(h -> h.getStatus() == HandoverStatus.PENDING && h.isOutgoingConfirmed()
                        && h.getIncomingStaff().getId().equals(handover.getIncomingStaff().getId()))
                .forEach(handoverHelper::accept);
        notificationService.notifyStaff(handover.getOutgoingStaff(), "Handover accepted",
                StaffDutyService.fullName(handover.getIncomingStaff().getUser()) + " accepted your "
                        + handover.getOutgoingShift().getShiftConfig().getName() + " handover.", "/staff/history");
    }

    private void reportDiscrepancy(ShiftHandoverEntity handover, VerifyHandoverRequest request) {
        if (request.getReason() == null || request.getReason().isBlank()) {
            throw new BusinessValidationException("Describe what does not match");
        }
        MeterReadingEntity opening = readingRepository
                .findByShiftAssignmentIdAndDispensingPointIdAndTenantIdAndIsDeletedFalse(
                        handover.getIncomingShift().getId(), handover.getDispensingPoint().getId(), handover.getTenantId())
                .orElse(null);
        if (opening == null) {
            if (request.getOcrExtractionId() == null) {
                throw new BusinessValidationException("Take a photo of the meter as you found it");
            }
            // The photo is this person's opening reading; saving it compares it with the closing reading.
            OpeningReadingRequest reading = new OpeningReadingRequest();
            reading.setShiftAssignmentId(handover.getIncomingShift().getId());
            reading.setDispensingPointId(handover.getDispensingPoint().getId());
            reading.setOcrExtractionId(request.getOcrExtractionId());
            meterReadingService.captureOpeningReading(reading);
        }
        handoverHelper.reportDiscrepancy(handover, request.getReason().trim());
    }

    /** Called when the owner rosters somebody: picks up nozzles whose last shift ended with nobody to take over. */
    @Transactional
    public void linkWaitingHandovers(List<ShiftAssignmentEntity> newAssignments) {
        for (ShiftAssignmentEntity next : newAssignments) {
            if (next.getDispensingPoint() == null) {
                continue;
            }
            assignmentRepository.findWaitingForHandover(next.getDispensingPoint().getId(),
                            next.getScheduledStartAt().minus(StaffDutyService.HANDOVER_WINDOW.multipliedBy(2)),
                            next.getScheduledStartAt()).stream().findFirst()
                    .filter(waiting -> !waiting.getStaffProfile().getId().equals(next.getStaffProfile().getId()))
                    .filter(waiting -> handoverRepository.findAllByOutgoingShiftIdInAndIsDeletedFalse(List.of(waiting.getId())).isEmpty())
                    .ifPresent(waiting -> {
                        MeterReadingEntity reading = readingRepository
                                .findByShiftAssignmentIdAndDispensingPointIdAndTenantIdAndIsDeletedFalse(
                                        waiting.getId(), waiting.getDispensingPoint().getId(), waiting.getTenantId())
                                .orElseThrow();
                        handoverHelper.openHandover(waiting, next, reading);
                        notificationService.notifyStaff(next.getStaffProfile(), "Handover waiting for you",
                                "Check the readings on " + next.getDispensingPoint().getName()
                                        + " and accept the handover.", "/staff/handover");
                    });
        }
    }

    /** The incoming person was taken off the roster, so the handover goes back to waiting for a successor. */
    @Transactional
    public void releaseHandovers(ShiftAssignmentEntity cancelled) {
        handoverRepository.findAllByIncomingShiftIdAndIsDeletedFalse(cancelled.getId()).stream()
                .filter(h -> h.getStatus() == HandoverStatus.PENDING)
                .forEach(h -> {
                    h.setDeleted(true);
                    h.setDeletedAt(Instant.now());
                    handoverRepository.save(h);
                });
    }

    public boolean hasLinkedHandover(ShiftAssignmentEntity outgoing) {
        return handoverRepository.findAllByOutgoingShiftIdInAndIsDeletedFalse(List.of(outgoing.getId())).stream()
                .anyMatch(h -> h.getStatus() == HandoverStatus.PENDING || h.getStatus() == HandoverStatus.DISCREPANCY);
    }

    private List<ShiftAssignmentEntity> openDuty(UUID assignmentId) {
        ShiftAssignmentEntity assignment = assignmentRepository
                .findByIdAndTenantIdAndIsDeletedFalse(assignmentId, SecurityContextUtils.getTenantId())
                .filter(a -> a.getStaffProfile().getUser().getId().equals(SecurityContextUtils.getUserId()))
                .orElseThrow(() -> new ResourceNotFoundException("Shift assignment not found"));
        stationRepository.findByIdForUpdate(assignment.getStation().getId(), assignment.getTenantId());
        List<ShiftAssignmentEntity> duty = paymentService.dutyOf(assignment);
        if (duty.stream().anyMatch(a -> a.getDispensingPoint() == null)) {
            throw new BusinessValidationException("This shift has no nozzle assigned. Ask the owner to update the Duty Roster");
        }
        if (duty.stream().noneMatch(a -> a.getStatus() == ShiftStatus.ACTIVE)) {
            throw new BusinessValidationException("This shift is not in progress");
        }
        return duty;
    }

    private static String paymentSummary(ShiftPaymentCollectionEntity payment) {
        BigDecimal difference = payment.getPaymentDifference();
        if (difference == null) {
            return "The sales amount is unknown because a fuel price is missing.";
        }
        return switch (difference.signum()) {
            case 0 -> "Payments match the expected sales.";
            case 1 -> "Payments are ₹" + difference + " above the expected sales.";
            default -> "Payments are ₹" + difference.abs() + " short of the expected sales.";
        };
    }
}
