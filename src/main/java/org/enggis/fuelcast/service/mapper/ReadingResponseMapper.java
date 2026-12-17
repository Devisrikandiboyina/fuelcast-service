package org.enggis.fuelcast.service.mapper;

import org.enggis.fuelcast.service.context.SecurityContextUtils;
import org.enggis.fuelcast.service.dto.response.CorrectionRequestResponse;
import org.enggis.fuelcast.service.dto.response.MeterReadingResponse;
import org.enggis.fuelcast.service.dto.response.ReadingEditState;
import org.enggis.fuelcast.service.entity.DispensingPointEntity;
import org.enggis.fuelcast.service.entity.MeterReadingEntity;
import org.enggis.fuelcast.service.entity.ReadingCorrectionRequestEntity;
import org.enggis.fuelcast.service.entity.ShiftAssignmentEntity;
import org.enggis.fuelcast.service.enums.CorrectionStatus;
import org.enggis.fuelcast.service.enums.ReadingType;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.List;

/** Reading and correction responses, including what the signed-in user may edit. */
@Component
public class ReadingResponseMapper {

    public MeterReadingResponse toReadingResponse(MeterReadingEntity r) {
        boolean activeEditGrant = r.isCanEdit() && !r.isEditUsed()
                && (r.getEditExpiresAt() == null || r.getEditExpiresAt().isAfter(Instant.now()))
                && SecurityContextUtils.getUserId().equals(r.getApprovedEditUserId());
        return MeterReadingResponse.builder()
                .id(r.getId())
                .stationId(r.getStation().getId())
                .stationName(r.getStation().getName())
                .tankId(r.getTank().getId())
                .tankName(r.getTank().getTankName())
                .dispensingPointId(r.getDispensingPoint().getId())
                .dispensingPointName(r.getDispensingPoint().getName())
                .fuelType(r.getDispensingPoint().getFuelType())
                .shiftAssignmentId(r.getShiftAssignment().getId())
                .submittedByUserId(r.getSubmittedByUserId())
                .openingOcrValue(r.getOpeningOcrValue())
                .openingTotalizerLiters(r.getOpeningTotalizerLiters())
                .openingImageUrl(r.getOpeningImageUrl())
                .openingCapturedAt(r.getOpeningCapturedAt())
                .closingOcrValue(r.getClosingOcrValue())
                .closingTotalizerLiters(r.getClosingTotalizerLiters())
                .closingImageUrl(r.getClosingImageUrl())
                .closingCapturedAt(r.getClosingCapturedAt())
                .consumedLiters(r.getConsumedLiters())
                .consumptionPosted(r.isConsumptionPosted())
                .status(r.getStatus())
                .flaggedInconsistent(r.isFlaggedInconsistent())
                .flagReason(r.getFlagReason())
                .canEdit(activeEditGrant)
                .editExpiresAt(r.getEditExpiresAt())
                .revisionNumber(r.getRevisionNumber())
                .build();
    }

    public CorrectionRequestResponse toCorrectionResponse(ReadingCorrectionRequestEntity c) {
        MeterReadingEntity reading = c.getMeterReading();
        DispensingPointEntity point = reading.getDispensingPoint();
        ShiftAssignmentEntity shift = reading.getShiftAssignment();
        boolean closing = c.readingType() == ReadingType.CLOSING;
        return CorrectionRequestResponse.builder()
                .id(c.getId())
                .meterReadingId(reading.getId())
                .stationId(c.getStation().getId())
                .stationName(c.getStation().getName())
                .requesterUserId(c.getRequesterUserId())
                .requesterName(c.getRequesterName())
                .readingType(c.readingType())
                .pumpName(point.getDispensingUnitName())
                .nozzleCode(point.getPointCode())
                .nozzleName(point.getName())
                .fuelType(point.getFuelType())
                .shiftName(shift.getShiftConfig().getName())
                .businessDate(reading.getBusinessDate())
                .ocrValue(closing ? reading.getClosingOcrValue() : reading.getOpeningOcrValue())
                .meterImageUrl(closing ? reading.getClosingImageUrl() : reading.getOpeningImageUrl())
                .originalOpeningLiters(c.getOriginalOpeningLiters())
                .originalClosingLiters(c.getOriginalClosingLiters())
                .proposedOpeningLiters(c.getProposedOpeningLiters())
                .proposedClosingLiters(c.getProposedClosingLiters())
                .reason(c.getReason())
                .evidenceImageUrl(c.getEvidenceImageUrl())
                .status(c.effectiveStatus())
                .canEdit(c.effectiveStatus() == CorrectionStatus.APPROVED
                        && c.getRequesterUserId().equals(SecurityContextUtils.getUserId()))
                .approverUserId(c.getApproverUserId())
                .approverName(c.getApproverName())
                .reviewNotes(c.getReviewNotes())
                .createdAt(c.getCreatedAt())
                .reviewedAt(c.getReviewedAt())
                .editExpiresAt(c.getEditExpiresAt())
                .appliedAt(c.getAppliedAt())
                .build();
    }

    /** {@code requests} are all correction requests of this reading, newest first. */
    public ReadingEditState toEditState(MeterReadingEntity reading, ReadingType type,
            List<ReadingCorrectionRequestEntity> requests) {
        boolean owner = reading.getSubmittedByUserId().equals(SecurityContextUtils.getUserId());
        boolean captured = type == ReadingType.OPENING || reading.getClosingTotalizerLiters() != null;
        boolean anyOpen = requests.stream().anyMatch(ReadingCorrectionRequestEntity::isOpen);
        ReadingCorrectionRequestEntity latest = requests.stream()
                .filter(r -> r.readingType() == type).findFirst().orElse(null);
        if (latest == null) {
            return new ReadingEditState(type, null, null, null, null, null, owner && captured && !anyOpen, false);
        }
        CorrectionStatus status = latest.effectiveStatus();
        return new ReadingEditState(type, latest.getId(), status,
                type == ReadingType.CLOSING ? latest.getProposedClosingLiters() : latest.getProposedOpeningLiters(),
                latest.getReviewNotes(), latest.getEditExpiresAt(),
                owner && !anyOpen && status != CorrectionStatus.APPLIED,
                owner && status == CorrectionStatus.APPROVED);
    }
}
