package org.enggis.fuelcast.service.service;

import org.enggis.fuelcast.service.dto.request.*;
import org.enggis.fuelcast.service.dto.response.*;

import java.util.List;
import java.util.UUID;

public interface AdminService {
    AdminDashboardResponse getDashboard();
    List<StationResponse> getAllPumps(String search, String status, String syncMode);
    StationResponse onboardPump(UUID distributorId, CreateStationRequest request);

    List<DistributorResponse> getDistributors(String search);
    DistributorResponse onboardDistributor(OnboardDistributorRequest request);
    DistributorResponse updateDistributorStatus(UUID distributorId, StatusUpdateRequest request);

    DataConnectionsResponse getDataConnections();
    DataConnectionsResponse retryFailedConnections(UUID stationId);

    PlatformSettingsResponse getPlatformSettings();
    PlatformSettingsResponse updatePlatformSettings(PlatformSettingsRequest request);
    List<HolidaySurgeRuleResponse> getHolidaySurges();
    HolidaySurgeRuleResponse createHolidaySurge(HolidaySurgeRuleRequest request);
    void deleteHolidaySurge(UUID id);

    List<NotificationTemplateResponse> getNotificationTemplates();
    NotificationTemplateResponse upsertNotificationTemplate(NotificationTemplateRequest request);

    List<DistributorInvoiceResponse> getInvoices();
    List<DistributorInvoiceResponse> generateMonthlyInvoices(String billingMonth);
    DistributorInvoiceResponse markInvoicePaid(UUID invoiceId);

    ForecastAccuracyResponse getForecastAccuracy();

    List<UserResponse> getAdminTeam();
    UserResponse inviteAdmin(InviteAdminRequest request);
    void revokeUserSessions(UUID userId);

    List<UserResponse> getUserDirectory(String search, String roleName);
    void triggerUserPasswordReset(UUID userId);
    void anonymizeUserForDsar(UUID userId);
}
