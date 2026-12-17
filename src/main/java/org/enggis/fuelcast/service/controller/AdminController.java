package org.enggis.fuelcast.service.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.enggis.fuelcast.service.dto.request.*;
import org.enggis.fuelcast.service.dto.response.*;
import org.enggis.fuelcast.service.service.AdminService;
import org.enggis.fuelcast.service.service.ApplicationLogService;
import org.springframework.data.domain.Page;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/admin")
@RequiredArgsConstructor
@PreAuthorize("hasRole('ADMIN')")
@Tag(name = "Platform Admin Operations", description = "All 11 Super Admin modules: overview, pumps, distributors, data connections, settings, notifications, billing, team & audit")
public class AdminController {

    private final AdminService adminService;
    private final ApplicationLogService applicationLogService;

    @GetMapping("/dashboard")
    @Operation(summary = "Platform Executive Overview")
    public ResponseEntity<ApiResponse<AdminDashboardResponse>> getDashboard() {
        return ResponseEntity.ok(ApiResponse.<AdminDashboardResponse>builder()
                .data(adminService.getDashboard())
                .message("Admin dashboard fetched successfully")
                .build());
    }

    @GetMapping("/pumps")
    @Operation(summary = "System-Wide Pump Stations Registry")
    public ResponseEntity<ApiResponse<List<StationResponse>>> getAllPumps(
            @RequestParam(required = false) String search,
            @RequestParam(required = false) String status,
            @RequestParam(required = false) String syncMode) {
        return ResponseEntity.ok(ApiResponse.<List<StationResponse>>builder()
                .data(adminService.getAllPumps(search, status, syncMode))
                .message("Pumps registry fetched successfully")
                .build());
    }

    @PostMapping("/pumps")
    @Operation(summary = "Onboard a pump station under a distributor")
    public ResponseEntity<ApiResponse<StationResponse>> onboardPump(
            @RequestParam UUID distributorId,
            @Valid @RequestBody CreateStationRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.<StationResponse>builder()
                .data(adminService.onboardPump(distributorId, request))
                .message("Pump station onboarded successfully")
                .build());
    }

    @GetMapping("/distributors")
    @Operation(summary = "Distributor Partner Management Directory")
    public ResponseEntity<ApiResponse<List<DistributorResponse>>> getDistributors(
            @RequestParam(required = false) String search) {
        return ResponseEntity.ok(ApiResponse.<List<DistributorResponse>>builder()
                .data(adminService.getDistributors(search))
                .message("Distributors fetched successfully")
                .build());
    }

    @PostMapping("/distributors")
    @Operation(summary = "Onboard a new distributor and provision user credentials")
    public ResponseEntity<ApiResponse<DistributorResponse>> onboardDistributor(
            @Valid @RequestBody OnboardDistributorRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.<DistributorResponse>builder()
                .data(adminService.onboardDistributor(request))
                .message("Distributor onboarded successfully")
                .build());
    }

    @PatchMapping("/distributors/{distributorId}/status")
    @Operation(summary = "Activate or deactivate a distributor")
    public ResponseEntity<ApiResponse<DistributorResponse>> updateDistributorStatus(
            @PathVariable UUID distributorId,
            @Valid @RequestBody StatusUpdateRequest request) {
        return ResponseEntity.ok(ApiResponse.<DistributorResponse>builder()
                .data(adminService.updateDistributorStatus(distributorId, request))
                .message("Distributor status updated successfully")
                .build());
    }

    @GetMapping("/data-connections")
    @Operation(summary = "Data Connections & Telemetry Pipelines")
    public ResponseEntity<ApiResponse<DataConnectionsResponse>> getDataConnections() {
        return ResponseEntity.ok(ApiResponse.<DataConnectionsResponse>builder()
                .data(adminService.getDataConnections())
                .message("Data connections fetched successfully")
                .build());
    }

    @PostMapping("/data-connections/retry")
    @Operation(summary = "Retry all failed telemetry connections or a single station")
    public ResponseEntity<ApiResponse<DataConnectionsResponse>> retryFailedConnections(
            @RequestParam(required = false) UUID stationId) {
        return ResponseEntity.ok(ApiResponse.<DataConnectionsResponse>builder()
                .data(adminService.retryFailedConnections(stationId))
                .message("Telemetry connection retry completed")
                .build());
    }

    @GetMapping("/settings")
    @Operation(summary = "Get Master Platform Settings")
    public ResponseEntity<ApiResponse<PlatformSettingsResponse>> getPlatformSettings() {
        return ResponseEntity.ok(ApiResponse.<PlatformSettingsResponse>builder()
                .data(adminService.getPlatformSettings())
                .message("Platform settings fetched successfully")
                .build());
    }

    @PutMapping("/settings")
    @Operation(summary = "Update Master Platform Settings & Security Policies")
    public ResponseEntity<ApiResponse<PlatformSettingsResponse>> updatePlatformSettings(
            @RequestBody PlatformSettingsRequest request) {
        return ResponseEntity.ok(ApiResponse.<PlatformSettingsResponse>builder()
                .data(adminService.updatePlatformSettings(request))
                .message("Platform settings updated successfully")
                .build());
    }

    @GetMapping("/settings/surges")
    @Operation(summary = "List Holiday & Festival Demand Surges")
    public ResponseEntity<ApiResponse<List<HolidaySurgeRuleResponse>>> getHolidaySurges() {
        return ResponseEntity.ok(ApiResponse.<List<HolidaySurgeRuleResponse>>builder()
                .data(adminService.getHolidaySurges())
                .message("Holiday surges fetched successfully")
                .build());
    }

    @PostMapping("/settings/surges")
    @Operation(summary = "Add Holiday & Festival Demand Surge rule")
    public ResponseEntity<ApiResponse<HolidaySurgeRuleResponse>> createHolidaySurge(
            @Valid @RequestBody HolidaySurgeRuleRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.<HolidaySurgeRuleResponse>builder()
                .data(adminService.createHolidaySurge(request))
                .message("Holiday surge rule created successfully")
                .build());
    }

    @DeleteMapping("/settings/surges/{id}")
    @Operation(summary = "Delete Holiday & Festival Demand Surge rule")
    public ResponseEntity<ApiResponse<Void>> deleteHolidaySurge(@PathVariable UUID id) {
        adminService.deleteHolidaySurge(id);
        return ResponseEntity.ok(ApiResponse.<Void>builder().message("Holiday surge rule deleted").build());
    }

    @GetMapping("/notification-templates")
    @Operation(summary = "List WhatsApp & SMS notification templates")
    public ResponseEntity<ApiResponse<List<NotificationTemplateResponse>>> getNotificationTemplates() {
        return ResponseEntity.ok(ApiResponse.<List<NotificationTemplateResponse>>builder()
                .data(adminService.getNotificationTemplates())
                .message("Notification templates fetched successfully")
                .build());
    }

    @PostMapping("/notification-templates")
    @Operation(summary = "Create or update WhatsApp & SMS notification template")
    public ResponseEntity<ApiResponse<NotificationTemplateResponse>> upsertNotificationTemplate(
            @Valid @RequestBody NotificationTemplateRequest request) {
        return ResponseEntity.ok(ApiResponse.<NotificationTemplateResponse>builder()
                .data(adminService.upsertNotificationTemplate(request))
                .message("Notification template saved successfully")
                .build());
    }

    @GetMapping("/billing/invoices")
    @Operation(summary = "List monthly distributor GST invoices")
    public ResponseEntity<ApiResponse<List<DistributorInvoiceResponse>>> getInvoices() {
        return ResponseEntity.ok(ApiResponse.<List<DistributorInvoiceResponse>>builder()
                .data(adminService.getInvoices())
                .message("Invoices fetched successfully")
                .build());
    }

    @PostMapping("/billing/generate-invoices")
    @Operation(summary = "Generate monthly GST invoices for all active distributors")
    public ResponseEntity<ApiResponse<List<DistributorInvoiceResponse>>> generateMonthlyInvoices(
            @RequestParam(required = false) String billingMonth) {
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.<List<DistributorInvoiceResponse>>builder()
                .data(adminService.generateMonthlyInvoices(billingMonth))
                .message("Monthly invoices generated successfully")
                .build());
    }

    @PatchMapping("/billing/invoices/{invoiceId}/mark-paid")
    @Operation(summary = "Mark a distributor invoice as PAID")
    public ResponseEntity<ApiResponse<DistributorInvoiceResponse>> markInvoicePaid(@PathVariable UUID invoiceId) {
        return ResponseEntity.ok(ApiResponse.<DistributorInvoiceResponse>builder()
                .data(adminService.markInvoicePaid(invoiceId))
                .message("Invoice marked as paid")
                .build());
    }

    @GetMapping("/forecast-accuracy")
    @Operation(summary = "AI Forecast Accuracy & Model Telemetry")
    public ResponseEntity<ApiResponse<ForecastAccuracyResponse>> getForecastAccuracy() {
        return ResponseEntity.ok(ApiResponse.<ForecastAccuracyResponse>builder()
                .data(adminService.getForecastAccuracy())
                .message("Forecast accuracy telemetry fetched successfully")
                .build());
    }

    @GetMapping("/team")
    @Operation(summary = "List Active Platform Administrators")
    public ResponseEntity<ApiResponse<List<UserResponse>>> getAdminTeam() {
        return ResponseEntity.ok(ApiResponse.<List<UserResponse>>builder()
                .data(adminService.getAdminTeam())
                .message("Platform team fetched successfully")
                .build());
    }

    @PostMapping("/team/invite")
    @Operation(summary = "Invite a new platform administrator")
    public ResponseEntity<ApiResponse<UserResponse>> inviteAdmin(@Valid @RequestBody InviteAdminRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.<UserResponse>builder()
                .data(adminService.inviteAdmin(request))
                .message("Platform admin invited successfully")
                .build());
    }

    @PostMapping("/team/{userId}/revoke-sessions")
    @Operation(summary = "Revoke all active refresh sessions for a user")
    public ResponseEntity<ApiResponse<Void>> revokeUserSessions(@PathVariable UUID userId) {
        adminService.revokeUserSessions(userId);
        return ResponseEntity.ok(ApiResponse.<Void>builder().message("User sessions revoked").build());
    }

    @GetMapping("/users")
    @Operation(summary = "Multi-Tenant User Directory")
    public ResponseEntity<ApiResponse<List<UserResponse>>> getUserDirectory(
            @RequestParam(required = false) String search,
            @RequestParam(required = false) String roleName) {
        return ResponseEntity.ok(ApiResponse.<List<UserResponse>>builder()
                .data(adminService.getUserDirectory(search, roleName))
                .message("User directory fetched successfully")
                .build());
    }

    @PostMapping("/users/{userId}/reset-password")
    @Operation(summary = "Trigger password reset OTP for a user")
    public ResponseEntity<ApiResponse<Void>> triggerUserPasswordReset(@PathVariable UUID userId) {
        adminService.triggerUserPasswordReset(userId);
        return ResponseEntity.ok(ApiResponse.<Void>builder().message("Password reset OTP triggered").build());
    }

    @GetMapping("/audit")
    @Operation(summary = "Audit & Compliance event trail")
    public ResponseEntity<ApiResponse<PagedResponse<ApplicationLogResponse>>> getAuditTrail(
            @RequestParam(required = false) String module,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "25") int size) {
        Page<ApplicationLogResponse> result = applicationLogService.getLogs(module, page, size);
        PagedResponse<ApplicationLogResponse> paged = new PagedResponse<>(
                result.getContent(), result.getNumber(), result.getSize(),
                result.getTotalElements(), result.getTotalPages(), result.isLast());
        return ResponseEntity.ok(ApiResponse.<PagedResponse<ApplicationLogResponse>>builder()
                .data(paged)
                .message("Audit logs fetched successfully")
                .build());
    }

    @PostMapping("/audit/dsar/{userId}/erasure")
    @Operation(summary = "Execute DPDPA Right to Erasure / user anonymization")
    public ResponseEntity<ApiResponse<Void>> anonymizeUserForDsar(@PathVariable UUID userId) {
        adminService.anonymizeUserForDsar(userId);
        return ResponseEntity.ok(ApiResponse.<Void>builder().message("User anonymized for DSAR compliance").build());
    }
}
