package org.enggis.fuelcast.service.service.impl;

import org.enggis.fuelcast.service.entity.OperationalAlertEntity;
import org.enggis.fuelcast.service.entity.StationEntity;
import org.enggis.fuelcast.service.entity.ShiftAssignmentEntity;
import org.enggis.fuelcast.service.service.NotificationService;
import org.enggis.fuelcast.service.enums.ShiftStatus;
import org.enggis.fuelcast.service.enums.AlertSeverity;
import org.enggis.fuelcast.service.repository.ShiftAssignmentRepository;
import lombok.RequiredArgsConstructor;
import org.enggis.fuelcast.service.entity.MeterReadingEntity;
import org.enggis.fuelcast.service.entity.ReadingCorrectionRequestEntity;
import org.enggis.fuelcast.service.entity.ShiftHandoverEntity;
import org.enggis.fuelcast.service.enums.HandoverStatus;
import org.enggis.fuelcast.service.enums.ReadingStatus;
import org.enggis.fuelcast.service.repository.MeterReadingRepository;
import org.enggis.fuelcast.service.repository.OperationalAlertRepository;
import org.enggis.fuelcast.service.repository.ShiftHandoverRepository;
import org.enggis.fuelcast.service.service.DailySalesService;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Component
@RequiredArgsConstructor
public class ShiftHandoverResolutionHelper {

    public static final String MISMATCH_PREFIX = "Meter reading mismatch";

    private final ShiftHandoverRepository shiftHandoverRepository;
    private final OperationalAlertRepository operationalAlertRepository;
    private final MeterReadingRepository meterReadingRepository;
    private final DailySalesService dailySalesService;
    private final ShiftAssignmentRepository shiftAssignmentRepository;
    private final NotificationService notificationService;

    @Transactional
    public void syncHandoversAfterReadingRevision(
            MeterReadingEntity savedReading,
            Optional<ReadingCorrectionRequestEntity> latestApprovedCorrection) {
        String tenantId = savedReading.getTenantId();
        List<ShiftHandoverEntity> linked = shiftHandoverRepository.findAllByReadingId(savedReading.getId(), tenantId);
        if (linked.isEmpty()) {
            return;
        }

        for (ShiftHandoverEntity handover : linked) {
            if (handover.getOutgoingReading() != null
                    && handover.getOutgoingReading().getId().equals(savedReading.getId())) {
                handover.setOutgoingClosingLiters(savedReading.getClosingTotalizerLiters());
            }
            if (handover.getIncomingReading() != null
                    && handover.getIncomingReading().getId().equals(savedReading.getId())) {
                handover.setIncomingOpeningLiters(savedReading.getOpeningTotalizerLiters());
            }

            if (handover.getOutgoingClosingLiters() != null && handover.getIncomingOpeningLiters() != null) {
                BigDecimal diff = handover.getIncomingOpeningLiters().subtract(handover.getOutgoingClosingLiters());
                handover.setDiscrepancyLiters(diff);

                if (diff.compareTo(BigDecimal.ZERO) == 0) {
                    handover.setDiscrepancyReason(null);
                    if (handover.getStatus() == HandoverStatus.DISCREPANCY) {
                        handover.setStatus(HandoverStatus.RESOLVED);
                        handover.setResolvedAt(Instant.now());
                        latestApprovedCorrection.ifPresent(corr -> {
                            handover.setResolvedByUserId(corr.getApproverUserId());
                            handover.setResolvedByName(corr.getApproverName());
                        });
                        handover.setResolutionNotes("Resolved via approved reading correction (revision #"
                                + savedReading.getRevisionNumber() + ")");
                        clearHandoverMismatchFlags(handover);
                        resolveLinkedAlert(handover.getAlertId());
                        completeOutgoingShift(handover);
                    } else if (handover.getStatus() == HandoverStatus.PENDING
                            && handover.isOutgoingConfirmed()
                            && handover.isIncomingConfirmed()) {
                        complete(handover);
                    }
                    shiftHandoverRepository.save(handover);
                    evaluateAffectedDates(handover);
                } else {
                    raiseDiscrepancy(handover, buildMismatchReason(handover, diff));
                    shiftHandoverRepository.save(handover);
                }
            } else {
                shiftHandoverRepository.save(handover);
            }
        }
    }

    public void clearHandoverMismatchFlags(ShiftHandoverEntity handover) {
        clearMismatchFlag(handover.getOutgoingReading());
        clearMismatchFlag(handover.getIncomingReading());
    }

    private void clearMismatchFlag(MeterReadingEntity reading) {
        if (reading == null || !reading.isFlaggedInconsistent()) {
            return;
        }
        if (reading.getFlagReason() != null && reading.getFlagReason().startsWith(MISMATCH_PREFIX)) {
            reading.setFlaggedInconsistent(false);
            reading.setFlagReason(null);
            if (reading.getStatus() == ReadingStatus.FLAGGED_INCONSISTENT) {
                reading.setStatus(reading.getClosingTotalizerLiters() != null
                        ? ReadingStatus.CLOSED_LOCKED
                        : ReadingStatus.OPENING_CAPTURED);
            }
            meterReadingRepository.save(reading);
        }
    }

    public void resolveLinkedAlert(UUID alertId) {
        if (alertId == null) {
            return;
        }
        operationalAlertRepository.findById(alertId)
                .filter(a -> !a.isDeleted() && !a.isResolved())
                .ifPresent(alert -> {
                    alert.setResolved(true);
                    alert.setResolvedAt(Instant.now());
                    operationalAlertRepository.save(alert);
                });
    }

    public void evaluateAffectedDates(ShiftHandoverEntity handover) {
        UUID stationId = handover.getStation().getId();
        dailySalesService.evaluateAndFinalizeIfAllShiftsCompleted(stationId, handover.getBusinessDate());
        if (handover.getIncomingBusinessDate() != null
                && !handover.getIncomingBusinessDate().equals(handover.getBusinessDate())) {
            dailySalesService.evaluateAndFinalizeIfAllShiftsCompleted(stationId, handover.getIncomingBusinessDate());
        }
    }

    public void recalculateAffectedDates(ShiftHandoverEntity handover) {
        UUID stationId = handover.getStation().getId();
        dailySalesService.recalculateIfPresent(stationId, handover.getBusinessDate());
        if (handover.getIncomingBusinessDate() != null
                && !handover.getIncomingBusinessDate().equals(handover.getBusinessDate())) {
            dailySalesService.recalculateIfPresent(stationId, handover.getIncomingBusinessDate());
        }
    }

    public String buildMismatchReason(ShiftHandoverEntity h, BigDecimal diff) {
        return MISMATCH_PREFIX + " on nozzle " + h.getDispensingPoint().getPointCode()
                + ": outgoing closing " + h.getOutgoingClosingLiters()
                + " L vs incoming opening " + h.getIncomingOpeningLiters()
                + " L (diff: " + diff + " L)";
    }

    /** Creates the handover of one closed nozzle, with the outgoing side already filled in and confirmed. */
    public void openHandover(ShiftAssignmentEntity outgoing, ShiftAssignmentEntity incoming, MeterReadingEntity closing) {
        Instant now = Instant.now();
        ShiftHandoverEntity handover = shiftHandoverRepository.save(ShiftHandoverEntity.builder()
                .station(outgoing.getStation())
                .dispensingPoint(outgoing.getDispensingPoint())
                .outgoingShift(outgoing)
                .incomingShift(incoming)
                .outgoingStaff(outgoing.getStaffProfile())
                .incomingStaff(incoming.getStaffProfile())
                .businessDate(outgoing.getShiftDate())
                .incomingBusinessDate(incoming.getShiftDate())
                .overnightHandover(outgoing.getShiftConfig().isOvernight() || incoming.getShiftConfig().isOvernight()
                        || !outgoing.getShiftDate().equals(incoming.getShiftDate()))
                .outgoingReading(closing)
                .outgoingOcrValue(closing.getClosingOcrValue())
                .outgoingClosingLiters(closing.getClosingTotalizerLiters())
                .outgoingImageUrl(closing.getClosingImageUrl())
                .outgoingSubmittedAt(now)
                .outgoingConfirmed(true)
                .outgoingConfirmedAt(now)
                .status(HandoverStatus.PENDING)
                .tenantId(outgoing.getTenantId())
                .build());
        meterReadingRepository.findByShiftAssignmentIdAndDispensingPointIdAndTenantIdAndIsDeletedFalse(
                incoming.getId(), outgoing.getDispensingPoint().getId(), outgoing.getTenantId())
                .ifPresent(opening -> compare(handover, opening));
    }

    /**
     * Checks a new opening reading against the handover of that nozzle. A mismatch reopens even an accepted handover,
     * because the photo is stronger evidence than the acceptance.
     */
    public void compareWithOpening(MeterReadingEntity opening) {
        shiftHandoverRepository.findAllByIncomingShiftIdAndIsDeletedFalse(opening.getShiftAssignment().getId()).stream()
                .filter(h -> h.getDispensingPoint().getId().equals(opening.getDispensingPoint().getId()))
                .filter(h -> h.getIncomingReading() == null && h.getOutgoingClosingLiters() != null)
                .forEach(h -> compare(h, opening));
    }

    private void compare(ShiftHandoverEntity handover, MeterReadingEntity opening) {
        handover.setIncomingReading(opening);
        handover.setIncomingOcrValue(opening.getOpeningOcrValue());
        handover.setIncomingOpeningLiters(opening.getOpeningTotalizerLiters());
        handover.setIncomingImageUrl(opening.getOpeningImageUrl());
        handover.setIncomingSubmittedAt(opening.getOpeningCapturedAt());
        evaluateReadings(handover);
        shiftHandoverRepository.save(handover);
    }

    /** Compares both sides once they exist, and completes the handover when they match and both confirmed. */
    public void evaluateReadings(ShiftHandoverEntity handover) {
        if (handover.getOutgoingClosingLiters() == null || handover.getIncomingOpeningLiters() == null) {
            return;
        }
        BigDecimal diff = handover.getIncomingOpeningLiters().subtract(handover.getOutgoingClosingLiters());
        handover.setDiscrepancyLiters(diff);
        if (diff.signum() != 0) {
            raiseDiscrepancy(handover, buildMismatchReason(handover, diff));
        } else {
            handover.setDiscrepancyReason(null);
            if (handover.isOutgoingConfirmed() && handover.isIncomingConfirmed()) {
                complete(handover);
            }
        }
    }

    public void accept(ShiftHandoverEntity handover) {
        handover.setIncomingConfirmed(true);
        handover.setIncomingConfirmedAt(Instant.now());
        complete(handover);
        shiftHandoverRepository.save(handover);
    }

    /** The incoming person's own words are kept even when the two meter values happen to match. */
    public void reportDiscrepancy(ShiftHandoverEntity handover, String reason) {
        String mismatch = handover.getDiscrepancyReason();
        raiseDiscrepancy(handover, mismatch != null ? mismatch + ". " + reason : reason);
        shiftHandoverRepository.save(handover);
    }

    private void raiseDiscrepancy(ShiftHandoverEntity handover, String fullReason) {
        String reason = fullReason.length() > 500 ? fullReason.substring(0, 500) : fullReason;
        handover.setStatus(HandoverStatus.DISCREPANCY);
        handover.setDiscrepancyReason(reason);
        if (handover.getDiscrepancyRaisedAt() == null) {
            handover.setDiscrepancyRaisedAt(Instant.now());
        }
        if (reason.startsWith(MISMATCH_PREFIX)) {
            flag(handover.getOutgoingReading(), reason);
            flag(handover.getIncomingReading(), reason);
        }
        if (handover.getAlertId() == null) {
            StationEntity station = handover.getStation();
            String title = "Shift Handover Discrepancy: " + handover.getDispensingPoint().getName();
            handover.setAlertId(operationalAlertRepository.save(OperationalAlertEntity.builder()
                    .distributor(station.getDistributor())
                    .station(station)
                    .tank(handover.getDispensingPoint().getTank())
                    .category("HANDOVER")
                    .severity(AlertSeverity.WARNING)
                    .title(title)
                    .message(reason)
                    .tenantId(handover.getTenantId())
                    .build()).getId());
            notificationService.notifyOwner(station, "Handover discrepancy", handover.getDispensingPoint().getName()
                    + ": " + reason, "/dealer/handovers");
        }
        recalculateAffectedDates(handover);
    }

    private void flag(MeterReadingEntity reading, String reason) {
        if (reading != null) {
            reading.setFlaggedInconsistent(true);
            reading.setFlagReason(reason);
            meterReadingRepository.save(reading);
        }
    }

    private void complete(ShiftHandoverEntity handover) {
        handover.setStatus(HandoverStatus.COMPLETED);
        handover.setCompletedAt(Instant.now());
        completeOutgoingShift(handover);
    }

    /** Duties closed through the staff portal wait in HANDOVER_PENDING until this point. */
    public void completeOutgoingShift(ShiftHandoverEntity handover) {
        ShiftAssignmentEntity outgoing = handover.getOutgoingShift();
        if (outgoing.getStatus() == ShiftStatus.HANDOVER_PENDING) {
            outgoing.setStatus(ShiftStatus.COMPLETED);
            shiftAssignmentRepository.saveAndFlush(outgoing);
            dailySalesService.evaluateAndFinalizeIfAllShiftsCompleted(outgoing.getStation().getId(), outgoing.getShiftDate());
        }
    }
}
