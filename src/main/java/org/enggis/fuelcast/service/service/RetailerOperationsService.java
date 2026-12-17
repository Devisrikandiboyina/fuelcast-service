package org.enggis.fuelcast.service.service;

import org.enggis.fuelcast.service.dto.request.*;
import org.enggis.fuelcast.service.dto.response.*;
import org.enggis.fuelcast.service.enums.DemandScenario;
import org.enggis.fuelcast.service.enums.DisputeCategory;
import org.enggis.fuelcast.service.enums.DisputeStatus;

import java.util.List;
import java.util.UUID;

public interface RetailerOperationsService {
    RetailerDashboardResponse getDashboard(UUID retailerId);
    List<StationResponse> getMyStations(UUID retailerId);
    StationResponse createMyStation(UUID retailerId, CreateStationRequest request);
    StationResponse getStationProfile(UUID stationId);
    StationResponse updateStationProfile(UUID stationId, UpdateStationProfileRequest request);
    FuelTankResponse recordDipReading(UUID tankId, UpdateTankDipRequest request);
    RetailerForecastResponse getStationForecast(UUID stationId, DemandScenario scenario);

    List<DispensingPointResponse> getDispensingPoints(UUID stationId);
    DispensingPointResponse createDispensingPoint(UUID stationId, DispensingPointRequest request);
    DispensingPointResponse updateDispensingPoint(UUID stationId, UUID pointId, DispensingPointRequest request);
    DispensingPointResponse updateDispensingPointStatus(UUID stationId, UUID pointId, StatusUpdateRequest request);
    FuelTankResponse configureTankNozzles(UUID stationId, UUID tankId, ConfigureTankNozzlesRequest request);
    TankSensorReadingResponse recordSensorReading(UUID tankId, SensorReadingRequest request);
    List<TankSensorReadingResponse> getSensorHistory(UUID stationId, UUID tankId);

    List<RefillOrderResponse> getMyRefillOrders(UUID retailerId);
    RefillOrderResponse requestRefill(UUID retailerId, CreateRefillOrderRequest request);
    RefillOrderResponse updateRefillRequest(UUID retailerId, UUID orderId, CreateRefillOrderRequest request);
    RefillOrderResponse confirmDelivery(UUID retailerId, UUID orderId, DecantRefillOrderRequest request);

    DisputeDashboardResponse getMyDisputes(UUID retailerId, DisputeCategory category, DisputeStatus status, String search);
    DisputeTicketResponse raiseDispute(UUID retailerId, CreateDisputeRequest request);

    List<OperationalAlertResponse> getStationAlerts(UUID retailerId, Boolean resolved);
    OperationalAlertResponse resolveStationAlert(UUID retailerId, UUID alertId);

    List<InventoryLedgerResponse> getTankLedger(UUID stationId, UUID tankId);
    PhysicalReconciliationResponse recordReconciliation(UUID stationId, PhysicalReconciliationRequest request);
    List<PhysicalReconciliationResponse> getReconciliations(UUID stationId);
}
