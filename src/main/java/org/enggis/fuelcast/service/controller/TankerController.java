package org.enggis.fuelcast.service.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.enggis.fuelcast.service.dto.request.TankerRequest;
import org.enggis.fuelcast.service.dto.response.ApiResponse;
import org.enggis.fuelcast.service.dto.response.TankerFleetResponse;
import org.enggis.fuelcast.service.dto.response.TankerResponse;
import org.enggis.fuelcast.service.enums.TankerStatus;
import org.enggis.fuelcast.service.service.TankerService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

@RestController
@RequestMapping("/distributor/tankers")
@RequiredArgsConstructor
@PreAuthorize("hasAnyRole('ADMIN', 'DISTRIBUTOR')")
@Tag(name = "Tanker Fleet Logistics", description = "Tanker fleet, compartments & driver assignment endpoints")
public class TankerController {

    private final TankerService tankerService;

    @GetMapping
    @Operation(summary = "Get fleet KPIs and tanker list")
    public ResponseEntity<ApiResponse<TankerFleetResponse>> getFleet(
            @RequestParam(required = false) UUID distributorId,
            @RequestParam(required = false) TankerStatus status,
            @RequestParam(required = false) String search) {
        return ResponseEntity.ok(ApiResponse.<TankerFleetResponse>builder()
                .data(tankerService.getFleet(distributorId, status, search))
                .message("Tanker fleet fetched successfully")
                .build());
    }

    @PostMapping
    @Operation(summary = "Add new tanker to fleet")
    public ResponseEntity<ApiResponse<TankerResponse>> addTanker(
            @RequestParam(required = false) UUID distributorId,
            @Valid @RequestBody TankerRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.<TankerResponse>builder()
                .data(tankerService.addTanker(distributorId, request))
                .message("Tanker added successfully")
                .build());
    }

    @PutMapping("/{tankerId}")
    @Operation(summary = "Update tanker configuration and assigned driver")
    public ResponseEntity<ApiResponse<TankerResponse>> updateTanker(
            @RequestParam(required = false) UUID distributorId,
            @PathVariable UUID tankerId,
            @RequestBody TankerRequest request) {
        return ResponseEntity.ok(ApiResponse.<TankerResponse>builder()
                .data(tankerService.updateTanker(distributorId, tankerId, request))
                .message("Tanker updated successfully")
                .build());
    }

    @PatchMapping("/{tankerId}/status")
    @Operation(summary = "Update tanker status and current mission")
    public ResponseEntity<ApiResponse<TankerResponse>> updateTankerStatus(
            @RequestParam(required = false) UUID distributorId,
            @PathVariable UUID tankerId,
            @RequestParam TankerStatus status,
            @RequestParam(required = false) String currentMission) {
        return ResponseEntity.ok(ApiResponse.<TankerResponse>builder()
                .data(tankerService.updateTankerStatus(distributorId, tankerId, status, currentMission))
                .message("Tanker status updated successfully")
                .build());
    }
}

