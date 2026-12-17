package org.enggis.fuelcast.service.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.enggis.fuelcast.service.dto.request.FuelPriceRequest;
import org.enggis.fuelcast.service.dto.request.StationLimitsRequest;
import org.enggis.fuelcast.service.dto.request.UpdatePumpRequest;
import org.enggis.fuelcast.service.dto.response.ApiResponse;
import org.enggis.fuelcast.service.dto.response.DipComparisonResponse;
import org.enggis.fuelcast.service.dto.response.FuelTestingResponse;
import org.enggis.fuelcast.service.dto.response.PumpResponse;
import org.enggis.fuelcast.service.dto.response.StaffDutyResponse;
import org.enggis.fuelcast.service.dto.response.StationSettingsResponse;
import org.enggis.fuelcast.service.dto.response.TankDipResponse;
import org.enggis.fuelcast.service.service.FuelTestingService;
import org.enggis.fuelcast.service.service.PumpService;
import org.enggis.fuelcast.service.service.ShiftPaymentService;
import org.enggis.fuelcast.service.service.StaffDutyService;
import org.enggis.fuelcast.service.service.StationSettingsService;
import org.enggis.fuelcast.service.service.TankDipService;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

/** What the owner sees of the staff's work, and the prices and limits that drive it. */
@RestController
@RequestMapping("/retailer/stations/{stationId}")
@RequiredArgsConstructor
@PreAuthorize("hasAnyRole('ADMIN', 'RETAILER')")
@Tag(name = "Station Monitoring", description = "Duties, fuel testing, dip comparison, pumps, fuel prices and limits")
public class StationMonitoringController {

    private final StaffDutyService staffDutyService;
    private final FuelTestingService fuelTestingService;
    private final TankDipService tankDipService;
    private final StationSettingsService stationSettingsService;
    private final ShiftPaymentService shiftPaymentService;
    private final PumpService pumpService;

    @GetMapping("/duties")
    @PreAuthorize("hasAnyRole('ADMIN', 'RETAILER') or hasAuthority('READING_CORRECTION:APPROVE')")
    @Operation(summary = "Duties of one date with readings, payments and handover status")
    public ResponseEntity<ApiResponse<List<StaffDutyResponse>>> getDuties(
            @PathVariable UUID stationId,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date) {
        return ResponseEntity.ok(ApiResponse.<List<StaffDutyResponse>>builder()
                .data(staffDutyService.getStationDuties(stationId, date))
                .message("Duties fetched successfully")
                .build());
    }

    @GetMapping("/fuel-testing")
    @PreAuthorize("hasAnyRole('ADMIN', 'RETAILER') or hasAuthority('READING_CORRECTION:APPROVE')")
    @Operation(summary = "Fuel tests of one date or a period, the last 7 days by default")
    public ResponseEntity<ApiResponse<List<FuelTestingResponse>>> getFuelTests(
            @PathVariable UUID stationId,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
            @RequestParam(required = false) UUID dispensingPointId) {
        return ResponseEntity.ok(ApiResponse.<List<FuelTestingResponse>>builder()
                .data(fuelTestingService.getStationTests(
                        stationId, date != null ? date : from, date != null ? date : to, dispensingPointId))
                .message("Fuel tests fetched successfully")
                .build());
    }

    @GetMapping("/dip-comparison")
    @Operation(summary = "Latest manual dip against the latest sensor reading for each tank")
    public ResponseEntity<ApiResponse<List<DipComparisonResponse>>> compareDips(@PathVariable UUID stationId) {
        return ResponseEntity.ok(ApiResponse.<List<DipComparisonResponse>>builder()
                .data(tankDipService.compare(stationId))
                .message("Dip comparison fetched successfully")
                .build());
    }

    @GetMapping("/dips")
    @Operation(summary = "Recent manual dips of every tank")
    public ResponseEntity<ApiResponse<List<TankDipResponse>>> getDips(@PathVariable UUID stationId) {
        return ResponseEntity.ok(ApiResponse.<List<TankDipResponse>>builder()
                .data(tankDipService.getStationDips(stationId))
                .message("Dips fetched successfully")
                .build());
    }

    @GetMapping("/operations-settings")
    @Operation(summary = "Current fuel prices and limits")
    public ResponseEntity<ApiResponse<StationSettingsResponse>> getSettings(@PathVariable UUID stationId) {
        return ResponseEntity.ok(ApiResponse.<StationSettingsResponse>builder()
                .data(stationSettingsService.getSettings(stationId))
                .message("Settings fetched successfully")
                .build());
    }

    @PutMapping("/operations-settings")
    @Operation(summary = "Update the testing limit and dip tolerance")
    public ResponseEntity<ApiResponse<StationSettingsResponse>> updateLimits(
            @PathVariable UUID stationId, @Valid @RequestBody StationLimitsRequest request) {
        return ResponseEntity.ok(ApiResponse.<StationSettingsResponse>builder()
                .data(stationSettingsService.updateLimits(stationId, request))
                .message("Limits updated")
                .build());
    }

    @PostMapping("/fuel-prices")
    @Operation(summary = "Set a new price for a fuel")
    public ResponseEntity<ApiResponse<StationSettingsResponse>> setFuelPrice(
            @PathVariable UUID stationId, @Valid @RequestBody FuelPriceRequest request) {
        StationSettingsResponse settings = stationSettingsService.setPrice(stationId, request);
        shiftPaymentService.fillMissingAmounts(stationId);
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.<StationSettingsResponse>builder()
                .data(settings)
                .message("Fuel price saved")
                .build());
    }

    @GetMapping("/pumps")
    @Operation(summary = "Pumps of the station")
    public ResponseEntity<ApiResponse<List<PumpResponse>>> getPumps(@PathVariable UUID stationId) {
        return ResponseEntity.ok(ApiResponse.<List<PumpResponse>>builder()
                .data(pumpService.getPumps(stationId))
                .message("Pumps fetched successfully")
                .build());
    }

    @PutMapping("/pumps/{pumpId}")
    @Operation(summary = "Rename, describe or deactivate a pump")
    public ResponseEntity<ApiResponse<PumpResponse>> updatePump(
            @PathVariable UUID stationId, @PathVariable UUID pumpId, @Valid @RequestBody UpdatePumpRequest request) {
        return ResponseEntity.ok(ApiResponse.<PumpResponse>builder()
                .data(pumpService.updatePump(stationId, pumpId, request))
                .message("Pump updated")
                .build());
    }
}
