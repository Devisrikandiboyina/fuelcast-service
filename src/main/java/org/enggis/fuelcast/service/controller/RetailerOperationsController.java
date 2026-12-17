package org.enggis.fuelcast.service.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.enggis.fuelcast.service.dto.request.*;
import org.enggis.fuelcast.service.dto.response.*;
import org.enggis.fuelcast.service.enums.DemandScenario;
import org.enggis.fuelcast.service.enums.DisputeCategory;
import org.enggis.fuelcast.service.enums.DisputeStatus;
import org.enggis.fuelcast.service.service.DailySalesService;
import org.enggis.fuelcast.service.service.RetailerOperationsService;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/retailer")
@RequiredArgsConstructor
@PreAuthorize("hasAnyRole('ADMIN', 'RETAILER')")
@Tag(name = "Retailer Operations", description = "Station dashboard, AI forecast, refill deliveries, disputes, alerts, station profile, daily sales & reconciliations")
public class RetailerOperationsController {

        private final RetailerOperationsService retailerService;
        private final DailySalesService dailySalesService;

        @GetMapping("/dashboard")
        @Operation(summary = "Get retailer dashboard with stations, tanks, active alerts & counts")
        public ResponseEntity<ApiResponse<RetailerDashboardResponse>> getDashboard(
                        @RequestParam(required = false) UUID retailerId) {
                return ResponseEntity.ok(ApiResponse.<RetailerDashboardResponse>builder()
                                .data(retailerService.getDashboard(retailerId))
                                .message("Retailer dashboard fetched successfully")
                                .build());
        }

        @GetMapping("/stations")
        @Operation(summary = "List retailer stations and tank telemetry")
        public ResponseEntity<ApiResponse<List<StationResponse>>> getMyStations(
                        @RequestParam(required = false) UUID retailerId) {
                return ResponseEntity.ok(ApiResponse.<List<StationResponse>>builder()
                                .data(retailerService.getMyStations(retailerId))
                                .message("Stations fetched successfully")
                                .build());
        }

        @PostMapping("/stations")
        @Operation(summary = "Register a new station under retailer plan allowance")
        public ResponseEntity<ApiResponse<StationResponse>> createMyStation(
                        @RequestParam(required = false) UUID retailerId,
                        @Valid @RequestBody CreateStationRequest request) {
                return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.<StationResponse>builder()
                                .data(retailerService.createMyStation(retailerId, request))
                                .message("Station created successfully")
                                .build());
        }

        @GetMapping("/stations/{stationId}/profile")
        @Operation(summary = "Get station profile, PESO license, depot & tank calibration")
        public ResponseEntity<ApiResponse<StationResponse>> getStationProfile(@PathVariable UUID stationId) {
                return ResponseEntity.ok(ApiResponse.<StationResponse>builder()
                                .data(retailerService.getStationProfile(stationId))
                                .message("Station profile fetched successfully")
                                .build());
        }

        @PutMapping("/stations/{stationId}/profile")
        @Operation(summary = "Update station profile, official email, PESO license & depot settings")
        public ResponseEntity<ApiResponse<StationResponse>> updateStationProfile(
                        @PathVariable UUID stationId,
                        @RequestBody UpdateStationProfileRequest request) {
                return ResponseEntity.ok(ApiResponse.<StationResponse>builder()
                                .data(retailerService.updateStationProfile(stationId, request))
                                .message("Station profile updated successfully")
                                .build());
        }

        @PatchMapping("/tanks/{tankId}/dip")
        @Operation(summary = "Record stick dip calibration reading for a station tank")
        public ResponseEntity<ApiResponse<FuelTankResponse>> recordDipReading(
                        @PathVariable UUID tankId,
                        @Valid @RequestBody UpdateTankDipRequest request) {
                return ResponseEntity.ok(ApiResponse.<FuelTankResponse>builder()
                                .data(retailerService.recordDipReading(tankId, request))
                                .message("Dip reading recorded successfully")
                                .build());
        }

        @GetMapping("/stations/{stationId}/forecast")
        @Operation(summary = "Get AI fuel depletion trajectory & demand scenario predictor")
        public ResponseEntity<ApiResponse<RetailerForecastResponse>> getStationForecast(
                        @PathVariable UUID stationId,
                        @RequestParam(required = false) DemandScenario scenario) {
                return ResponseEntity.ok(ApiResponse.<RetailerForecastResponse>builder()
                                .data(retailerService.getStationForecast(stationId, scenario))
                                .message("Fuel forecast fetched successfully")
                                .build());
        }

        @GetMapping("/stations/{stationId}/dispensing-points")
        @PreAuthorize("hasAnyRole('ADMIN', 'RETAILER', 'STAFF')")
        @Operation(summary = "List dispensing points/nozzles for a station")
        public ResponseEntity<ApiResponse<List<DispensingPointResponse>>> getDispensingPoints(
                        @PathVariable UUID stationId) {
                return ResponseEntity.ok(ApiResponse.<List<DispensingPointResponse>>builder()
                                .data(retailerService.getDispensingPoints(stationId))
                                .message("Dispensing points fetched successfully")
                                .build());
        }

        @PostMapping("/stations/{stationId}/dispensing-points")
        @Operation(summary = "Configure a dispensing point/nozzle linked to a tank")
        public ResponseEntity<ApiResponse<DispensingPointResponse>> createDispensingPoint(
                        @PathVariable UUID stationId,
                        @Valid @RequestBody DispensingPointRequest request) {
                return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.<DispensingPointResponse>builder()
                                .data(retailerService.createDispensingPoint(stationId, request))
                                .message("Dispensing point created successfully")
                                .build());
        }

        @PutMapping("/stations/{stationId}/dispensing-points/{pointId}")
        @Operation(summary = "Update a nozzle/dispensing point and its fuel tank association")
        public ResponseEntity<ApiResponse<DispensingPointResponse>> updateDispensingPoint(
                        @PathVariable UUID stationId,
                        @PathVariable UUID pointId,
                        @RequestBody DispensingPointRequest request) {
                return ResponseEntity.ok(ApiResponse.<DispensingPointResponse>builder()
                                .data(retailerService.updateDispensingPoint(stationId, pointId, request))
                                .message("Dispensing point updated successfully")
                                .build());
        }

        @PatchMapping("/stations/{stationId}/dispensing-points/{pointId}/status")
        @Operation(summary = "Activate or deactivate a nozzle/dispensing point")
        public ResponseEntity<ApiResponse<DispensingPointResponse>> updateDispensingPointStatus(
                        @PathVariable UUID stationId,
                        @PathVariable UUID pointId,
                        @Valid @RequestBody StatusUpdateRequest request) {
                return ResponseEntity.ok(ApiResponse.<DispensingPointResponse>builder()
                                .data(retailerService.updateDispensingPointStatus(stationId, pointId, request))
                                .message("Dispensing point status updated successfully")
                                .build());
        }

        @PostMapping("/stations/{stationId}/tanks/{tankId}/configure-nozzles")
        @Operation(summary = "Configure number of dispensing points/nozzles on a ground tank")
        public ResponseEntity<ApiResponse<FuelTankResponse>> configureTankNozzles(
                        @PathVariable UUID stationId,
                        @PathVariable UUID tankId,
                        @Valid @RequestBody ConfigureTankNozzlesRequest request) {
                return ResponseEntity.ok(ApiResponse.<FuelTankResponse>builder()
                                .data(retailerService.configureTankNozzles(stationId, tankId, request))
                                .message("Tank nozzles configured successfully")
                                .build());
        }

        @PostMapping("/tanks/{tankId}/sensor-reading")
        @Operation(summary = "Record sensor reading for a ground tank")
        public ResponseEntity<ApiResponse<TankSensorReadingResponse>> recordSensorReading(
                        @PathVariable UUID tankId,
                        @Valid @RequestBody SensorReadingRequest request) {
                return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.<TankSensorReadingResponse>builder()
                                .data(retailerService.recordSensorReading(tankId, request))
                                .message("Sensor reading recorded successfully")
                                .build());
        }

        @GetMapping("/stations/{stationId}/tanks/{tankId}/sensor-history")
        @Operation(summary = "Get daily sensor reading history for a ground tank")
        public ResponseEntity<ApiResponse<List<TankSensorReadingResponse>>> getSensorHistory(
                        @PathVariable UUID stationId,
                        @PathVariable UUID tankId) {
                return ResponseEntity.ok(ApiResponse.<List<TankSensorReadingResponse>>builder()
                                .data(retailerService.getSensorHistory(stationId, tankId))
                                .message("Sensor history fetched successfully")
                                .build());
        }

        @GetMapping("/refills")
        @Operation(summary = "List retailer refill requests and deliveries")
        public ResponseEntity<ApiResponse<List<RefillOrderResponse>>> getMyRefillOrders(
                        @RequestParam(required = false) UUID retailerId) {
                return ResponseEntity.ok(ApiResponse.<List<RefillOrderResponse>>builder()
                                .data(retailerService.getMyRefillOrders(retailerId))
                                .message("Refill orders fetched successfully")
                                .build());
        }

        @PostMapping("/refills")
        @Operation(summary = "Submit a fuel refill request to distributor")
        public ResponseEntity<ApiResponse<RefillOrderResponse>> requestRefill(
                        @RequestParam(required = false) UUID retailerId,
                        @Valid @RequestBody CreateRefillOrderRequest request) {
                return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.<RefillOrderResponse>builder()
                                .data(retailerService.requestRefill(retailerId, request))
                                .message("Refill request submitted successfully")
                                .build());
        }

        @PutMapping("/refills/{orderId}")
        @Operation(summary = "Edit an unconfirmed refill request")
        public ResponseEntity<ApiResponse<RefillOrderResponse>> updateRefillRequest(
                        @RequestParam(required = false) UUID retailerId,
                        @PathVariable UUID orderId,
                        @RequestBody CreateRefillOrderRequest request) {
                return ResponseEntity.ok(ApiResponse.<RefillOrderResponse>builder()
                                .data(retailerService.updateRefillRequest(retailerId, orderId, request))
                                .message("Refill request updated successfully")
                                .build());
        }

        @PostMapping("/refills/{orderId}/confirm-delivery")
        @Operation(summary = "Confirm actual received fuel quantity and update tank ledger")
        public ResponseEntity<ApiResponse<RefillOrderResponse>> confirmDelivery(
                        @RequestParam(required = false) UUID retailerId,
                        @PathVariable UUID orderId,
                        @Valid @RequestBody DecantRefillOrderRequest request) {
                return ResponseEntity.ok(ApiResponse.<RefillOrderResponse>builder()
                                .data(retailerService.confirmDelivery(retailerId, orderId, request))
                                .message("Delivery confirmed and tank ledger updated")
                                .build());
        }

        @GetMapping("/disputes")
        @Operation(summary = "List delivery disputes & concerns raised by the retailer")
        public ResponseEntity<ApiResponse<DisputeDashboardResponse>> getMyDisputes(
                        @RequestParam(required = false) UUID retailerId,
                        @RequestParam(required = false) DisputeCategory category,
                        @RequestParam(required = false) DisputeStatus status,
                        @RequestParam(required = false) String search) {
                return ResponseEntity.ok(ApiResponse.<DisputeDashboardResponse>builder()
                                .data(retailerService.getMyDisputes(retailerId, category, status, search))
                                .message("Disputes fetched successfully")
                                .build());
        }

        @PostMapping("/disputes")
        @Operation(summary = "Raise a delivery dispute or complaint to regional distributor")
        public ResponseEntity<ApiResponse<DisputeTicketResponse>> raiseDispute(
                        @RequestParam(required = false) UUID retailerId,
                        @Valid @RequestBody CreateDisputeRequest request) {
                return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.<DisputeTicketResponse>builder()
                                .data(retailerService.raiseDispute(retailerId, request))
                                .message("Dispute raised successfully")
                                .build());
        }

        @GetMapping("/alerts")
        @Operation(summary = "List station alerts and telemetry warnings")
        public ResponseEntity<ApiResponse<List<OperationalAlertResponse>>> getStationAlerts(
                        @RequestParam(required = false) UUID retailerId,
                        @RequestParam(required = false) Boolean resolved) {
                return ResponseEntity.ok(ApiResponse.<List<OperationalAlertResponse>>builder()
                                .data(retailerService.getStationAlerts(retailerId, resolved))
                                .message("Station alerts fetched successfully")
                                .build());
        }

        @PatchMapping("/alerts/{alertId}/resolve")
        @Operation(summary = "Resolve a station alert")
        public ResponseEntity<ApiResponse<OperationalAlertResponse>> resolveStationAlert(
                        @RequestParam(required = false) UUID retailerId,
                        @PathVariable UUID alertId) {
                return ResponseEntity.ok(ApiResponse.<OperationalAlertResponse>builder()
                                .data(retailerService.resolveStationAlert(retailerId, alertId))
                                .message("Station alert resolved")
                                .build());
        }

        @GetMapping("/stations/{stationId}/tanks/{tankId}/ledger")
        @Operation(summary = "Get auditable tank inventory ledger")
        public ResponseEntity<ApiResponse<List<InventoryLedgerResponse>>> getTankLedger(
                        @PathVariable UUID stationId,
                        @PathVariable UUID tankId) {
                return ResponseEntity.ok(ApiResponse.<List<InventoryLedgerResponse>>builder()
                                .data(retailerService.getTankLedger(stationId, tankId))
                                .message("Tank ledger fetched successfully")
                                .build());
        }

        @PostMapping("/stations/{stationId}/reconciliations")
        @Operation(summary = "Record independent physical dip measurement and compare against calculated stock")
        public ResponseEntity<ApiResponse<PhysicalReconciliationResponse>> recordReconciliation(
                        @PathVariable UUID stationId,
                        @Valid @RequestBody PhysicalReconciliationRequest request) {
                return ResponseEntity.status(HttpStatus.CREATED)
                                .body(ApiResponse.<PhysicalReconciliationResponse>builder()
                                                .data(retailerService.recordReconciliation(stationId, request))
                                                .message("Physical reconciliation recorded successfully")
                                                .build());
        }

        @GetMapping("/stations/{stationId}/reconciliations")
        @Operation(summary = "List physical reconciliations for a station")
        public ResponseEntity<ApiResponse<List<PhysicalReconciliationResponse>>> getReconciliations(
                        @PathVariable UUID stationId) {
                return ResponseEntity.ok(ApiResponse.<List<PhysicalReconciliationResponse>>builder()
                                .data(retailerService.getReconciliations(stationId))
                                .message("Reconciliations fetched successfully")
                                .build());
        }

        @GetMapping("/stations/{stationId}/daily-sales")
        @PreAuthorize("hasAnyRole('ADMIN', 'RETAILER', 'DISTRIBUTOR')")
        @Operation(summary = "Get daily fuel sales summary (nozzle-wise, shift-wise & fuel-type-wise)")
        public ResponseEntity<ApiResponse<DailySalesSummaryResponse>> getDailySales(
                        @PathVariable UUID stationId,
                        @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date) {
                return ResponseEntity.ok(ApiResponse.<DailySalesSummaryResponse>builder()
                                .data(dailySalesService.getDailySales(stationId, date))
                                .message("Daily sales fetched successfully")
                                .build());
        }

        @GetMapping("/stations/{stationId}/daily-sales/history")
        @PreAuthorize("hasAnyRole('ADMIN', 'RETAILER', 'DISTRIBUTOR')")
        @Operation(summary = "Get daily fuel sales history for a date range")
        public ResponseEntity<ApiResponse<List<DailySalesSummaryResponse>>> getDailySalesHistory(
                        @PathVariable UUID stationId,
                        @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate startDate,
                        @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate endDate) {
                return ResponseEntity.ok(ApiResponse.<List<DailySalesSummaryResponse>>builder()
                                .data(dailySalesService.getDailySalesHistory(stationId, startDate, endDate))
                                .message("Daily sales history fetched successfully")
                                .build());
        }

        @PostMapping("/stations/{stationId}/daily-sales/recalculate")
        @Operation(summary = "Recalculate daily fuel sales for a business date")
        public ResponseEntity<ApiResponse<DailySalesSummaryResponse>> recalculateDailySales(
                        @PathVariable UUID stationId,
                        @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date) {
                return ResponseEntity.ok(ApiResponse.<DailySalesSummaryResponse>builder()
                                .data(dailySalesService.recalculateDailySales(stationId, date))
                                .message("Daily sales recalculated successfully")
                                .build());
        }

        @PostMapping("/stations/{stationId}/daily-sales/finalize")
        @PreAuthorize("hasAnyRole('ADMIN', 'RETAILER') or hasAuthority('READING_CORRECTION:APPROVE')")
        @Operation(summary = "Finalize daily fuel sales for a business date (blocked if unresolved handover discrepancies exist)")
        public ResponseEntity<ApiResponse<DailySalesSummaryResponse>> finalizeDailySales(
                        @PathVariable UUID stationId,
                        @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date) {
                return ResponseEntity.ok(ApiResponse.<DailySalesSummaryResponse>builder()
                                .data(dailySalesService.finalizeDailySales(stationId, date))
                                .message("Daily sales finalized successfully")
                                .build());
        }
}
