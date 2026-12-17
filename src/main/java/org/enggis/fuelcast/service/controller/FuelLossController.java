package org.enggis.fuelcast.service.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.enggis.fuelcast.service.dto.request.EvaporationRequest;
import org.enggis.fuelcast.service.dto.request.ReviewTestingRequest;
import org.enggis.fuelcast.service.dto.request.VerifyEvaporationRequest;
import org.enggis.fuelcast.service.dto.response.ApiResponse;
import org.enggis.fuelcast.service.dto.response.FuelTestingResponse;
import org.enggis.fuelcast.service.dto.response.TankEvaporationResponse;
import org.enggis.fuelcast.service.service.FuelTestingService;
import org.enggis.fuelcast.service.service.TankEvaporationService;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

/** Shared by the owner and by staff the owner has allowed to dip tanks or approve records. */
@RestController
@RequiredArgsConstructor
@Tag(name = "Fuel Loss Control", description = "Testing review and tank evaporation reconciliation")
public class FuelLossController {

    private static final String APPROVER = "hasAnyRole('ADMIN', 'RETAILER') or hasAuthority('READING_CORRECTION:APPROVE')";
    private static final String DIPPER = "hasAnyRole('ADMIN', 'RETAILER') or hasAuthority('TANK_DIP:CREATE')";

    private final FuelTestingService fuelTestingService;
    private final TankEvaporationService evaporationService;

    @PostMapping("/retailer/fuel-testing/{testingId}/review")
    @PreAuthorize(APPROVER)
    @Operation(summary = "Approve testing above the limit, or keep it flagged")
    public ResponseEntity<ApiResponse<FuelTestingResponse>> reviewFuelTest(
            @PathVariable UUID testingId, @Valid @RequestBody ReviewTestingRequest request) {
        return ResponseEntity.ok(ApiResponse.<FuelTestingResponse>builder()
                .data(fuelTestingService.review(testingId, request))
                .message("Fuel test reviewed")
                .build());
    }

    @GetMapping("/retailer/stations/{stationId}/evaporation")
    @PreAuthorize(APPROVER + " or hasAuthority('TANK_DIP:CREATE')")
    @Operation(summary = "Stock reconciliation of every tank on one date, today by default")
    public ResponseEntity<ApiResponse<List<TankEvaporationResponse>>> getEvaporation(
            @PathVariable UUID stationId,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date) {
        return ResponseEntity.ok(ApiResponse.<List<TankEvaporationResponse>>builder()
                .data(evaporationService.getStationSummary(stationId, date))
                .message("Tank reconciliation fetched successfully")
                .build());
    }

    @PostMapping("/staff/tanks/{tankId}/evaporation")
    @PreAuthorize(DIPPER)
    @Operation(summary = "Log the physical dip and reported evaporation of a tank")
    public ResponseEntity<ApiResponse<TankEvaporationResponse>> reportEvaporation(
            @PathVariable UUID tankId, @Valid @RequestBody EvaporationRequest request) {
        return ResponseEntity.ok(ApiResponse.<TankEvaporationResponse>builder()
                .data(evaporationService.report(tankId, request))
                .message("Dip and evaporation saved")
                .build());
    }

    @PostMapping("/retailer/evaporation/{recordId}/verify")
    @PreAuthorize(APPROVER)
    @Operation(summary = "Verify reported evaporation")
    public ResponseEntity<ApiResponse<TankEvaporationResponse>> verifyEvaporation(
            @PathVariable UUID recordId, @Valid @RequestBody VerifyEvaporationRequest request) {
        return ResponseEntity.ok(ApiResponse.<TankEvaporationResponse>builder()
                .data(evaporationService.verify(recordId, request))
                .message("Evaporation verified")
                .build());
    }
}
