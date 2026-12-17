package org.enggis.fuelcast.service.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.enggis.fuelcast.service.dto.response.ApiResponse;
import org.enggis.fuelcast.service.dto.response.DistributorDashboardResponse;
import org.enggis.fuelcast.service.dto.response.OperationalAlertResponse;
import org.enggis.fuelcast.service.service.DistributorDashboardService;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/distributor")
@RequiredArgsConstructor
@PreAuthorize("hasAnyRole('ADMIN', 'DISTRIBUTOR')")
@Tag(name = "Distributor Dashboard & Alerts", description = "Network KPIs, depletion forecast, urgent pumps & operations alerts")
public class DistributorDashboardController {

    private final DistributorDashboardService dashboardService;

    @GetMapping("/dashboard")
    @Operation(summary = "Get distributor dashboard metrics, 14-day projection, risk breakdown & urgent pumps")
    public ResponseEntity<ApiResponse<DistributorDashboardResponse>> getDashboard(
            @RequestParam(required = false) UUID distributorId) {
        return ResponseEntity.ok(ApiResponse.<DistributorDashboardResponse>builder()
                .data(dashboardService.getDashboard(distributorId))
                .message("Distributor dashboard fetched successfully")
                .build());
    }

    @PostMapping("/dashboard/refresh-dips")
    @Operation(summary = "Sync tank dip telemetry and re-evaluate low-stock alerts")
    public ResponseEntity<ApiResponse<DistributorDashboardResponse>> refreshDips(
            @RequestParam(required = false) UUID distributorId) {
        return ResponseEntity.ok(ApiResponse.<DistributorDashboardResponse>builder()
                .data(dashboardService.refreshDips(distributorId))
                .message("Tank dip telemetry refreshed successfully")
                .build());
    }

    @GetMapping("/alerts")
    @Operation(summary = "List operations alerts")
    public ResponseEntity<ApiResponse<List<OperationalAlertResponse>>> getAlerts(
            @RequestParam(required = false) UUID distributorId,
            @RequestParam(required = false) Boolean resolved) {
        return ResponseEntity.ok(ApiResponse.<List<OperationalAlertResponse>>builder()
                .data(dashboardService.getAlerts(distributorId, resolved))
                .message("Alerts fetched successfully")
                .build());
    }

    @PatchMapping("/alerts/{alertId}/resolve")
    @Operation(summary = "Mark an alert resolved")
    public ResponseEntity<ApiResponse<OperationalAlertResponse>> resolveAlert(
            @RequestParam(required = false) UUID distributorId,
            @PathVariable UUID alertId) {
        return ResponseEntity.ok(ApiResponse.<OperationalAlertResponse>builder()
                .data(dashboardService.resolveAlert(distributorId, alertId))
                .message("Alert resolved successfully")
                .build());
    }
}

