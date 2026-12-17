package org.enggis.fuelcast.service.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.enggis.fuelcast.service.dto.request.*;
import org.enggis.fuelcast.service.dto.response.ApiResponse;
import org.enggis.fuelcast.service.dto.response.FuelTankResponse;
import org.enggis.fuelcast.service.dto.response.StationResponse;
import org.enggis.fuelcast.service.dto.response.TankSensorReadingResponse;
import org.enggis.fuelcast.service.enums.TankRiskStatus;
import org.enggis.fuelcast.service.service.StationTankService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/distributor")
@RequiredArgsConstructor
@PreAuthorize("hasAnyRole('ADMIN', 'DISTRIBUTOR')")
@Tag(name = "Station & Tank Telemetry", description = "Network Map stations and Horizontal Tank telemetry endpoints")
public class StationTankController {

    private final StationTankService stationTankService;

    @GetMapping("/stations")
    @Operation(summary = "List stations with coordinates and tank risk statuses (Network Map)")
    public ResponseEntity<ApiResponse<List<StationResponse>>> getStations(
            @RequestParam(required = false) UUID distributorId,
            @RequestParam(required = false) String city,
            @RequestParam(required = false) TankRiskStatus riskStatus,
            @RequestParam(required = false) String search) {
        return ResponseEntity.ok(ApiResponse.<List<StationResponse>>builder()
                .data(stationTankService.getStations(distributorId, city, riskStatus, search))
                .message("Stations fetched successfully")
                .build());
    }

    @GetMapping("/stations/{stationId}")
    @Operation(summary = "Get station details with horizontal tank visualizers")
    public ResponseEntity<ApiResponse<StationResponse>> getStationById(
            @RequestParam(required = false) UUID distributorId,
            @PathVariable UUID stationId) {
        return ResponseEntity.ok(ApiResponse.<StationResponse>builder()
                .data(stationTankService.getStationById(distributorId, stationId))
                .message("Station fetched successfully")
                .build());
    }

    @PostMapping("/stations")
    @Operation(summary = "Register a new station under a retailer")
    public ResponseEntity<ApiResponse<StationResponse>> createStation(
            @RequestParam(required = false) UUID distributorId,
            @Valid @RequestBody CreateStationRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.<StationResponse>builder()
                .data(stationTankService.createStation(distributorId, request))
                .message("Station created successfully")
                .build());
    }

    @PostMapping("/stations/{stationId}/tanks")
    @Operation(summary = "Add a fuel tank to a station")
    public ResponseEntity<ApiResponse<FuelTankResponse>> addTankToStation(
            @RequestParam(required = false) UUID distributorId,
            @PathVariable UUID stationId,
            @Valid @RequestBody CreateTankRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.<FuelTankResponse>builder()
                .data(stationTankService.addTankToStation(distributorId, stationId, request))
                .message("Fuel tank added successfully")
                .build());
    }

    @PatchMapping("/tanks/{tankId}/dip")
    @Operation(summary = "Update tank dip volume & evaluate low-stock alert")
    public ResponseEntity<ApiResponse<FuelTankResponse>> updateTankDip(
            @RequestParam(required = false) UUID distributorId,
            @PathVariable UUID tankId,
            @Valid @RequestBody UpdateTankDipRequest request) {
        return ResponseEntity.ok(ApiResponse.<FuelTankResponse>builder()
                .data(stationTankService.updateTankDip(distributorId, tankId, request))
                .message("Tank dip updated successfully")
                .build());
    }

    @PostMapping("/tanks/{tankId}/configure-nozzles")
    @Operation(summary = "Configure number of dispensing points/nozzles on a ground tank")
    public ResponseEntity<ApiResponse<FuelTankResponse>> configureTankNozzles(
            @RequestParam(required = false) UUID distributorId,
            @PathVariable UUID tankId,
            @Valid @RequestBody ConfigureTankNozzlesRequest request) {
        return ResponseEntity.ok(ApiResponse.<FuelTankResponse>builder()
                .data(stationTankService.configureTankNozzles(distributorId, tankId, request))
                .message("Tank nozzles configured successfully")
                .build());
    }

    @PostMapping("/tanks/{tankId}/sensor-reading")
    @Operation(summary = "Ingest a ground tank sensor telemetry reading")
    public ResponseEntity<ApiResponse<TankSensorReadingResponse>> recordSensorReading(
            @RequestParam(required = false) UUID distributorId,
            @PathVariable UUID tankId,
            @Valid @RequestBody SensorReadingRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.<TankSensorReadingResponse>builder()
                .data(stationTankService.recordSensorReading(distributorId, tankId, request))
                .message("Tank sensor reading recorded successfully")
                .build());
    }

    @GetMapping("/tanks/{tankId}/sensor-history")
    @Operation(summary = "Get daily sensor reading history for a ground tank")
    public ResponseEntity<ApiResponse<List<TankSensorReadingResponse>>> getSensorHistory(
            @RequestParam(required = false) UUID distributorId,
            @PathVariable UUID tankId) {
        return ResponseEntity.ok(ApiResponse.<List<TankSensorReadingResponse>>builder()
                .data(stationTankService.getSensorHistory(distributorId, tankId))
                .message("Tank sensor history fetched successfully")
                .build());
    }
}

