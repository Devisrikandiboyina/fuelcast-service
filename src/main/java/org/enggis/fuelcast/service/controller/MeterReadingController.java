package org.enggis.fuelcast.service.controller;

import org.enggis.fuelcast.service.dto.response.ReadingEditState;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.enggis.fuelcast.service.dto.request.*;
import org.enggis.fuelcast.service.dto.response.ApiResponse;
import org.enggis.fuelcast.service.dto.response.CorrectionRequestResponse;
import org.enggis.fuelcast.service.dto.response.MeterReadingResponse;
import org.enggis.fuelcast.service.enums.CorrectionStatus;
import org.enggis.fuelcast.service.service.MeterReadingService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequiredArgsConstructor
@Tag(name = "Meter Readings & Corrections", description = "OCR-assisted opening/closing meter readings and controlled approval-gated revisions")
public class MeterReadingController {

    private final MeterReadingService meterReadingService;

    @PostMapping("/staff/readings/opening")
    @PreAuthorize("hasAnyRole('ADMIN', 'RETAILER', 'STAFF')")
    @Operation(summary = "Capture opening meter reading with OCR value and evidence")
    public ResponseEntity<ApiResponse<MeterReadingResponse>> captureOpeningReading(
            @Valid @RequestBody OpeningReadingRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.<MeterReadingResponse>builder()
                .data(meterReadingService.captureOpeningReading(request))
                .message("Opening reading captured and locked")
                .build());
    }

    @PostMapping("/staff/readings/closing")
    @PreAuthorize("hasAnyRole('ADMIN', 'RETAILER', 'STAFF')")
    @Operation(summary = "Capture closing meter reading, lock reading & post tank consumption")
    public ResponseEntity<ApiResponse<MeterReadingResponse>> captureClosingReading(
            @Valid @RequestBody ClosingReadingRequest request) {
        return ResponseEntity.ok(ApiResponse.<MeterReadingResponse>builder()
                .data(meterReadingService.captureClosingReading(request))
                .message("Closing reading captured, locked & tank consumption posted")
                .build());
    }

    @GetMapping("/staff/readings/my-readings")
    @PreAuthorize("hasAnyRole('ADMIN', 'RETAILER', 'STAFF')")
    @Operation(summary = "Get meter readings submitted by current user")
    public ResponseEntity<ApiResponse<List<MeterReadingResponse>>> getMyReadings() {
        return ResponseEntity.ok(ApiResponse.<List<MeterReadingResponse>>builder()
                .data(meterReadingService.getMyReadings())
                .message("Readings fetched successfully")
                .build());
    }

    @GetMapping("/retailer/stations/{stationId}/readings")
    @PreAuthorize("hasAnyRole('ADMIN', 'RETAILER') or hasAuthority('READING_CORRECTION:APPROVE')")
    @Operation(summary = "List meter readings for a station")
    public ResponseEntity<ApiResponse<List<MeterReadingResponse>>> getStationReadings(@PathVariable UUID stationId) {
        return ResponseEntity.ok(ApiResponse.<List<MeterReadingResponse>>builder()
                .data(meterReadingService.getReadings(stationId))
                .message("Station readings fetched successfully")
                .build());
    }

    @PostMapping({"/staff/readings/{readingId}/correction-request", "/staff/readings/{readingId}/edit-requests"})
    @PreAuthorize("hasAnyRole('ADMIN', 'RETAILER', 'STAFF')")
    @Operation(summary = "Submit a reading correction request with reason and evidence")
    public ResponseEntity<ApiResponse<CorrectionRequestResponse>> requestCorrection(
            @PathVariable UUID readingId,
            @Valid @RequestBody CreateCorrectionRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.<CorrectionRequestResponse>builder()
                .data(meterReadingService.requestCorrection(readingId, request))
                .message("Correction request submitted for manager review")
                .build());
    }

    @GetMapping("/retailer/stations/{stationId}/corrections")
    @PreAuthorize("hasAnyRole('ADMIN', 'RETAILER') or hasAuthority('READING_CORRECTION:APPROVE')")
    @Operation(summary = "List reading correction requests for a station")
    public ResponseEntity<ApiResponse<List<CorrectionRequestResponse>>> getCorrectionRequests(
            @PathVariable UUID stationId,
            @RequestParam(required = false) CorrectionStatus status) {
        return ResponseEntity.ok(ApiResponse.<List<CorrectionRequestResponse>>builder()
                .data(meterReadingService.getCorrectionRequests(stationId, status))
                .message("Correction requests fetched successfully")
                .build());
    }

    @PostMapping("/retailer/corrections/{correctionId}/review")
    @PreAuthorize("hasAnyRole('ADMIN', 'RETAILER') or hasAuthority('READING_CORRECTION:APPROVE')")
    @Operation(summary = "Approve or reject a reading correction request (explicit authority required; rejects self-approval)")
    public ResponseEntity<ApiResponse<CorrectionRequestResponse>> reviewCorrection(
            @PathVariable UUID correctionId,
            @Valid @RequestBody ReviewCorrectionRequest request) {
        return ResponseEntity.ok(ApiResponse.<CorrectionRequestResponse>builder()
                .data(meterReadingService.reviewCorrection(correctionId, request))
                .message("Correction request reviewed")
                .build());
    }

    @PatchMapping("/staff/readings/{readingId}/correction")
    @PreAuthorize("hasRole('STAFF')")
    @Operation(summary = "Apply the approved correction (single use, time limited, approved value only)")
    public ResponseEntity<ApiResponse<MeterReadingResponse>> applyCorrection(
            @PathVariable UUID readingId, @RequestBody ReadingRevisionRequest request) {
        return applyApprovedRevision(readingId, request);
    }

    @PutMapping("/staff/readings/{readingId}")
    @PreAuthorize("hasAnyRole('ADMIN', 'RETAILER', 'STAFF')")
    @Operation(summary = "Apply an approved reading revision (single-use, time-limited edit grant)")
    public ResponseEntity<ApiResponse<MeterReadingResponse>> applyApprovedRevision(
            @PathVariable UUID readingId,
            @RequestBody ReadingRevisionRequest request) {
        return ResponseEntity.ok(ApiResponse.<MeterReadingResponse>builder()
                .data(meterReadingService.applyApprovedRevision(readingId, request))
                .message("Reading revision applied, inventory adjusted & reading re-locked")
                .build());
    }

    @GetMapping("/staff/reading-edit-requests")
    @PreAuthorize("hasRole('STAFF')")
    @Operation(summary = "Correction requests of the signed-in staff member")
    public ResponseEntity<ApiResponse<List<CorrectionRequestResponse>>> getMyEditRequests() {
        return ResponseEntity.ok(ApiResponse.<List<CorrectionRequestResponse>>builder()
                .data(meterReadingService.getMyCorrectionRequests())
                .message("Edit requests fetched successfully")
                .build());
    }

    @GetMapping("/staff/readings/{readingId}/edit-status")
    @PreAuthorize("hasRole('STAFF')")
    @Operation(summary = "Request status and canEdit for the opening and closing reading")
    public ResponseEntity<ApiResponse<List<ReadingEditState>>> getEditStatus(@PathVariable UUID readingId) {
        return ResponseEntity.ok(ApiResponse.<List<ReadingEditState>>builder()
                .data(meterReadingService.getEditStatus(readingId))
                .message("Edit status fetched successfully")
                .build());
    }

    @GetMapping("/retailer/reading-edit-requests")
    @PreAuthorize("hasAnyRole('ADMIN', 'RETAILER') or hasAuthority('READING_CORRECTION:APPROVE')")
    @Operation(summary = "Correction requests across the stations in scope")
    public ResponseEntity<ApiResponse<List<CorrectionRequestResponse>>> getEditRequests(
            @RequestParam(required = false) CorrectionStatus status) {
        return ResponseEntity.ok(ApiResponse.<List<CorrectionRequestResponse>>builder()
                .data(meterReadingService.getRetailerCorrectionRequests(status))
                .message("Edit requests fetched successfully")
                .build());
    }

    @GetMapping("/retailer/reading-edit-requests/{requestId}")
    @PreAuthorize("hasAnyRole('ADMIN', 'RETAILER') or hasAuthority('READING_CORRECTION:APPROVE')")
    @Operation(summary = "One correction request with its evidence")
    public ResponseEntity<ApiResponse<CorrectionRequestResponse>> getEditRequest(@PathVariable UUID requestId) {
        return ResponseEntity.ok(ApiResponse.<CorrectionRequestResponse>builder()
                .data(meterReadingService.getCorrectionRequest(requestId))
                .message("Edit request fetched successfully")
                .build());
    }

    @PatchMapping("/retailer/reading-edit-requests/{requestId}/approve")
    @PreAuthorize("hasAnyRole('ADMIN', 'RETAILER') or hasAuthority('READING_CORRECTION:APPROVE')")
    @Operation(summary = "Approve a correction for one timed use")
    public ResponseEntity<ApiResponse<CorrectionRequestResponse>> approveEditRequest(
            @PathVariable UUID requestId, @Valid @RequestBody ReviewDecisionRequest request) {
        return ResponseEntity.ok(ApiResponse.<CorrectionRequestResponse>builder()
                .data(review(requestId, true, request))
                .message("Correction approved")
                .build());
    }

    @PatchMapping("/retailer/reading-edit-requests/{requestId}/reject")
    @PreAuthorize("hasAnyRole('ADMIN', 'RETAILER') or hasAuthority('READING_CORRECTION:APPROVE')")
    @Operation(summary = "Reject a correction and keep the reading locked")
    public ResponseEntity<ApiResponse<CorrectionRequestResponse>> rejectEditRequest(
            @PathVariable UUID requestId, @Valid @RequestBody ReviewDecisionRequest request) {
        return ResponseEntity.ok(ApiResponse.<CorrectionRequestResponse>builder()
                .data(review(requestId, false, request))
                .message("Correction rejected")
                .build());
    }

    private CorrectionRequestResponse review(UUID requestId, boolean approved, ReviewDecisionRequest decision) {
        ReviewCorrectionRequest request = new ReviewCorrectionRequest();
        request.setApproved(approved);
        request.setReviewNotes(decision.getReviewNotes());
        request.setEditWindowMinutes(decision.getEditWindowMinutes());
        return meterReadingService.reviewCorrection(requestId, request);
    }
}
