package org.enggis.fuelcast.service.controller;

import org.enggis.fuelcast.service.service.OcrService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.enggis.fuelcast.service.dto.request.*;
import org.enggis.fuelcast.service.dto.response.ApiResponse;
import org.enggis.fuelcast.service.dto.response.ShiftHandoverResponse;
import org.enggis.fuelcast.service.enums.HandoverStatus;
import org.enggis.fuelcast.service.service.ShiftHandoverService;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

@RestController
@RequiredArgsConstructor
@Tag(name = "Shift Handovers", description = "Nozzle-level shift handover with independent OCR verification, dual confirmation & discrepancy resolution")
public class ShiftHandoverController {

    private final ShiftHandoverService shiftHandoverService;
    private final OcrService ocrService;

    @PostMapping("/staff/handovers")
    @PreAuthorize("hasAnyRole('ADMIN', 'RETAILER', 'STAFF')")
    @Operation(summary = "Initiate a shift handover between outgoing and incoming staff for a nozzle")
    public ResponseEntity<ApiResponse<ShiftHandoverResponse>> initiateHandover(
            @Valid @RequestBody InitiateHandoverRequest request) {
        ocrService.rejectTypedValueFromStaff();
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.<ShiftHandoverResponse>builder()
                .data(shiftHandoverService.initiateHandover(request))
                .message("Shift handover initiated")
                .build());
    }

    @PostMapping("/staff/handovers/outgoing-reading")
    @PreAuthorize("hasAnyRole('ADMIN', 'RETAILER', 'STAFF')")
    @Operation(summary = "Submit outgoing staff closing meter reading via OCR for handover")
    public ResponseEntity<ApiResponse<ShiftHandoverResponse>> submitOutgoingReadingDirect(
            @Valid @RequestBody HandoverOutgoingReadingRequest request) {
        ocrService.rejectTypedValueFromStaff();
        return ResponseEntity.ok(ApiResponse.<ShiftHandoverResponse>builder()
                .data(shiftHandoverService.submitOutgoingReading(null, request))
                .message("Outgoing handover reading submitted")
                .build());
    }

    @PostMapping("/staff/handovers/{handoverId}/outgoing-reading")
    @PreAuthorize("hasAnyRole('ADMIN', 'RETAILER', 'STAFF')")
    @Operation(summary = "Submit outgoing staff closing meter reading via OCR for an existing handover")
    public ResponseEntity<ApiResponse<ShiftHandoverResponse>> submitOutgoingReading(
            @PathVariable UUID handoverId,
            @Valid @RequestBody HandoverOutgoingReadingRequest request) {
        ocrService.rejectTypedValueFromStaff();
        return ResponseEntity.ok(ApiResponse.<ShiftHandoverResponse>builder()
                .data(shiftHandoverService.submitOutgoingReading(handoverId, request))
                .message("Outgoing handover reading submitted")
                .build());
    }

    @PostMapping("/staff/handovers/incoming-reading")
    @PreAuthorize("hasAnyRole('ADMIN', 'RETAILER', 'STAFF')")
    @Operation(summary = "Submit incoming staff opening meter reading via OCR for handover")
    public ResponseEntity<ApiResponse<ShiftHandoverResponse>> submitIncomingReadingDirect(
            @Valid @RequestBody HandoverIncomingReadingRequest request) {
        ocrService.rejectTypedValueFromStaff();
        return ResponseEntity.ok(ApiResponse.<ShiftHandoverResponse>builder()
                .data(shiftHandoverService.submitIncomingReading(null, request))
                .message("Incoming handover reading submitted")
                .build());
    }

    @PostMapping("/staff/handovers/{handoverId}/incoming-reading")
    @PreAuthorize("hasAnyRole('ADMIN', 'RETAILER', 'STAFF')")
    @Operation(summary = "Submit incoming staff opening meter reading via OCR for an existing handover")
    public ResponseEntity<ApiResponse<ShiftHandoverResponse>> submitIncomingReading(
            @PathVariable UUID handoverId,
            @Valid @RequestBody HandoverIncomingReadingRequest request) {
        ocrService.rejectTypedValueFromStaff();
        return ResponseEntity.ok(ApiResponse.<ShiftHandoverResponse>builder()
                .data(shiftHandoverService.submitIncomingReading(handoverId, request))
                .message("Incoming handover reading submitted")
                .build());
    }

    @PostMapping("/staff/handovers/{handoverId}/confirm")
    @PreAuthorize("hasAnyRole('ADMIN', 'RETAILER', 'STAFF')")
    @Operation(summary = "Confirm shift handover by outgoing or incoming staff")
    public ResponseEntity<ApiResponse<ShiftHandoverResponse>> confirmHandover(
            @PathVariable UUID handoverId,
            @RequestBody(required = false) ConfirmHandoverRequest request) {
        ocrService.rejectTypedValueFromStaff();
        return ResponseEntity.ok(ApiResponse.<ShiftHandoverResponse>builder()
                .data(shiftHandoverService.confirmHandover(handoverId, request))
                .message("Handover confirmation recorded")
                .build());
    }

    @GetMapping("/staff/handovers/my-handovers")
    @PreAuthorize("hasAnyRole('ADMIN', 'RETAILER', 'STAFF')")
    @Operation(summary = "List shift handovers involving the current staff member")
    public ResponseEntity<ApiResponse<List<ShiftHandoverResponse>>> getMyHandovers() {
        return ResponseEntity.ok(ApiResponse.<List<ShiftHandoverResponse>>builder()
                .data(shiftHandoverService.getMyHandovers())
                .message("Shift handovers fetched successfully")
                .build());
    }

    @GetMapping({"/staff/handovers/{handoverId}", "/retailer/handovers/{handoverId}"})
    @PreAuthorize("hasAnyRole('ADMIN', 'RETAILER', 'STAFF')")
    @Operation(summary = "Get shift handover details")
    public ResponseEntity<ApiResponse<ShiftHandoverResponse>> getHandover(@PathVariable UUID handoverId) {
        return ResponseEntity.ok(ApiResponse.<ShiftHandoverResponse>builder()
                .data(shiftHandoverService.getHandover(handoverId))
                .message("Shift handover fetched successfully")
                .build());
    }

    @GetMapping("/retailer/stations/{stationId}/handovers")
    @PreAuthorize("hasAnyRole('ADMIN', 'RETAILER') or hasAuthority('READING_CORRECTION:APPROVE')")
    @Operation(summary = "List station shift handovers with optional status, date, nozzle & overnight filters")
    public ResponseEntity<ApiResponse<List<ShiftHandoverResponse>>> getStationHandovers(
            @PathVariable UUID stationId,
            @RequestParam(required = false) HandoverStatus status,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date,
            @RequestParam(required = false) UUID dispensingPointId,
            @RequestParam(required = false) Boolean overnightOnly) {
        return ResponseEntity.ok(ApiResponse.<List<ShiftHandoverResponse>>builder()
                .data(shiftHandoverService.getStationHandovers(stationId, status, date, dispensingPointId, overnightOnly))
                .message("Station handovers fetched successfully")
                .build());
    }

    @PostMapping("/retailer/handovers/{handoverId}/resolve")
    @PreAuthorize("hasAnyRole('ADMIN', 'RETAILER') or hasAuthority('READING_CORRECTION:APPROVE')")
    @Operation(summary = "Resolve a handover discrepancy after reading correction approval")
    public ResponseEntity<ApiResponse<ShiftHandoverResponse>> resolveDiscrepancy(
            @PathVariable UUID handoverId,
            @RequestBody(required = false) ResolveHandoverDiscrepancyRequest request) {
        return ResponseEntity.ok(ApiResponse.<ShiftHandoverResponse>builder()
                .data(shiftHandoverService.resolveDiscrepancy(handoverId, request))
                .message("Shift handover discrepancy resolved")
                .build());
    }
}

