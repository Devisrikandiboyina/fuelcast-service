package org.enggis.fuelcast.service.service.impl;

import org.enggis.fuelcast.service.service.PumpService;
import lombok.RequiredArgsConstructor;
import org.enggis.fuelcast.service.context.SecurityContextUtils;
import org.enggis.fuelcast.service.dto.request.*;
import org.enggis.fuelcast.service.dto.response.*;
import org.enggis.fuelcast.service.entity.*;
import org.enggis.fuelcast.service.enums.*;
import org.enggis.fuelcast.service.exception.BusinessValidationException;
import org.enggis.fuelcast.service.exception.ResourceNotFoundException;
import org.enggis.fuelcast.service.exception.UnauthorizedAccessException;
import org.enggis.fuelcast.service.repository.*;
import org.enggis.fuelcast.service.service.RetailerOperationsService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.time.LocalDate;
import java.util.*;

@Service
@RequiredArgsConstructor
public class RetailerOperationsServiceImpl implements RetailerOperationsService {

    private final RetailerScopeHelper retailerScopeHelper;
    private final StationRepository stationRepository;
    private final FuelTankRepository fuelTankRepository;
    private final DispensingPointRepository dispensingPointRepository;
    private final PumpService pumpService;
    private final RefillOrderRepository refillOrderRepository;
    private final RefillOrderServiceImpl refillOrderService;
    private final StationTankServiceImpl stationTankService;
    private final StaffProfileRepository staffProfileRepository;
    private final ReadingCorrectionRequestRepository correctionRepository;
    private final OperationalAlertRepository operationalAlertRepository;
    private final InventoryLedgerEntryRepository ledgerRepository;
    private final PhysicalReconciliationRepository reconciliationRepository;
    private final DisputeTicketRepository disputeTicketRepository;
    private final DisputeTicketServiceImpl disputeTicketService;

    @Override
    @Transactional(readOnly = true)
    public RetailerDashboardResponse getDashboard(UUID retailerId) {
        RetailerEntity retailer = retailerScopeHelper.resolveRetailer(retailerId);
        String tenantId = retailer.getTenantId();

        List<StationEntity> stations = stationRepository
                .findAllByRetailerIdAndTenantIdAndIsDeletedFalse(retailer.getId(), tenantId);
        List<StationResponse> stationResponses = stations.stream()
                .map(s -> stationTankService.toStationResponse(s,
                        fuelTankRepository.findAllByStationIdAndTenantIdAndIsDeletedFalse(s.getId(), tenantId)))
                .toList();

        long activeStaff = staffProfileRepository.findAllByRetailerIdAndTenantIdAndIsDeletedFalse(retailer.getId(), tenantId)
                .stream().filter(StaffProfileEntity::isActive).count();

        long openCorrections = stations.stream()
                .mapToLong(s -> correctionRepository
                        .findAllByStationIdAndStatusAndTenantIdAndIsDeletedFalseOrderByCreatedAtDesc(
                                s.getId(), CorrectionStatus.PENDING, tenantId).size())
                .sum();

        long pendingRefills = refillOrderRepository
                .findAllByRetailerIdAndTenantIdAndIsDeletedFalseOrderByCreatedAtDesc(retailer.getId(), tenantId)
                .stream().filter(o -> o.getStatus() != RefillOrderStatus.DELIVERED && o.getStatus() != RefillOrderStatus.REJECTED)
                .count();

        List<OperationalAlertResponse> alerts = getStationAlerts(retailer.getId(), false);

        return RetailerDashboardResponse.builder()
                .businessName(retailer.getBusinessName())
                .subscriptionPlan(retailer.getSubscriptionPlan().name())
                .stationCount(stations.size())
                .maxStationsAllowed(retailer.getMaxStationsAllowed())
                .activeStaffCount(activeStaff)
                .openCorrectionRequestsCount(openCorrections)
                .pendingRefillRequestsCount(pendingRefills)
                .stations(stationResponses)
                .activeAlerts(alerts)
                .build();
    }

    @Override
    @Transactional(readOnly = true)
    public List<StationResponse> getMyStations(UUID retailerId) {
        RetailerEntity retailer = retailerScopeHelper.resolveRetailer(retailerId);
        String tenantId = retailer.getTenantId();
        return stationRepository.findAllByRetailerIdAndTenantIdAndIsDeletedFalse(retailer.getId(), tenantId)
                .stream()
                .map(s -> stationTankService.toStationResponse(s,
                        fuelTankRepository.findAllByStationIdAndTenantIdAndIsDeletedFalse(s.getId(), tenantId)))
                .toList();
    }

    @Override
    @Transactional
    public StationResponse createMyStation(UUID retailerId, CreateStationRequest request) {
        RetailerEntity retailer = retailerScopeHelper.resolveRetailer(retailerId);
        request.setRetailerId(retailer.getId());
        return stationTankService.createStationForRetailer(retailer, request);
    }

    @Override
    @Transactional(readOnly = true)
    public StationResponse getStationProfile(UUID stationId) {
        StationEntity station = retailerScopeHelper.resolveAccessibleStation(stationId, null);
        List<FuelTankEntity> tanks = fuelTankRepository
                .findAllByStationIdAndTenantIdAndIsDeletedFalse(station.getId(), station.getTenantId());
        return stationTankService.toStationResponse(station, tanks);
    }

    @Override
    @Transactional
    public StationResponse updateStationProfile(UUID stationId, UpdateStationProfileRequest request) {
        StationEntity station = retailerScopeHelper.resolveAccessibleStation(stationId, null);
        if (request.getName() != null && !request.getName().isBlank()) station.setName(request.getName().trim());
        if (request.getOfficialEmail() != null) station.setOfficialEmail(request.getOfficialEmail().trim());
        if (request.getAddress() != null) station.setAddress(request.getAddress());
        if (request.getCity() != null) station.setCity(request.getCity());
        if (request.getState() != null) station.setState(request.getState());
        if (request.getLatitude() != null) station.setLatitude(request.getLatitude());
        if (request.getLongitude() != null) station.setLongitude(request.getLongitude());
        if (request.getDepotName() != null) station.setDepotName(request.getDepotName());
        if (request.getDeliveryLeadDays() != null && request.getDeliveryLeadDays() > 0) {
            station.setDeliveryLeadDays(request.getDeliveryLeadDays());
        }
        if (request.getPesoLicenseNumber() != null) station.setPesoLicenseNumber(request.getPesoLicenseNumber());
        if (request.getSyncMode() != null) station.setSyncMode(request.getSyncMode());

        StationEntity saved = stationRepository.save(station);
        List<FuelTankEntity> tanks = fuelTankRepository
                .findAllByStationIdAndTenantIdAndIsDeletedFalse(saved.getId(), saved.getTenantId());
        return stationTankService.toStationResponse(saved, tanks);
    }

    @Override
    @Transactional
    public FuelTankResponse recordDipReading(UUID tankId, UpdateTankDipRequest request) {
        FuelTankEntity tank = fuelTankRepository.findById(tankId)
                .filter(t -> !t.isDeleted())
                .orElseThrow(() -> new ResourceNotFoundException("Tank not found with id: " + tankId));
        retailerScopeHelper.resolveAccessibleStation(tank.getStation().getId(), null);
        return stationTankService.updateTankDipInternal(tank, request);
    }

    @Override
    @Transactional(readOnly = true)
    public RetailerForecastResponse getStationForecast(UUID stationId, DemandScenario scenario) {
        StationEntity station = retailerScopeHelper.resolveAccessibleStation(stationId, null);
        DemandScenario activeScenario = scenario != null ? scenario : DemandScenario.WEEKDAY;
        BigDecimal mult = BigDecimal.valueOf(activeScenario.getMultiplier());

        List<FuelTankEntity> tanks = fuelTankRepository
                .findAllByStationIdAndTenantIdAndIsDeletedFalse(station.getId(), station.getTenantId());

        double minHoursToEmpty = 999.0;
        String criticalTankName = null;
        BigDecimal totalDailySales = BigDecimal.ZERO;
        BigDecimal totalInflowRequired = BigDecimal.ZERO;
        List<RetailerForecastResponse.TankForecastItem> tankForecasts = new ArrayList<>();

        BigDecimal dieselVol = BigDecimal.ZERO;
        BigDecimal petrolVol = BigDecimal.ZERO;
        BigDecimal powerVol = BigDecimal.ZERO;
        BigDecimal dieselBurn = BigDecimal.ZERO;
        BigDecimal petrolBurn = BigDecimal.ZERO;
        BigDecimal powerBurn = BigDecimal.ZERO;

        for (FuelTankEntity t : tanks) {
            BigDecimal adjustedDailyBurn = t.getAvgDailySalesLiters().multiply(mult).setScale(2, RoundingMode.HALF_UP);
            totalDailySales = totalDailySales.add(adjustedDailyBurn);

            double daysLeft = adjustedDailyBurn.signum() > 0
                    ? t.getCurrentVolumeLiters().divide(adjustedDailyBurn, 2, RoundingMode.HALF_UP).doubleValue()
                    : 99.0;
            double hoursLeft = Math.round(daysLeft * 24.0 * 10.0) / 10.0;
            if (hoursLeft < minHoursToEmpty) {
                minHoursToEmpty = hoursLeft;
                criticalTankName = t.getTankName();
            }

            BigDecimal recommended = BigDecimal.ZERO;
            if (daysLeft < station.getDeliveryLeadDays() + 2) {
                recommended = t.computeFreeUllageLiters();
                totalInflowRequired = totalInflowRequired.add(recommended);
            }

            if (t.getFuelType() == FuelType.DIESEL) {
                dieselVol = dieselVol.add(t.getCurrentVolumeLiters());
                dieselBurn = dieselBurn.add(adjustedDailyBurn);
            } else if (t.getFuelType() == FuelType.PETROL) {
                petrolVol = petrolVol.add(t.getCurrentVolumeLiters());
                petrolBurn = petrolBurn.add(adjustedDailyBurn);
            } else if (t.getFuelType() == FuelType.POWER_PETROL) {
                powerVol = powerVol.add(t.getCurrentVolumeLiters());
                powerBurn = powerBurn.add(adjustedDailyBurn);
            }

            tankForecasts.add(RetailerForecastResponse.TankForecastItem.builder()
                    .tankId(t.getId())
                    .tankName(t.getTankName())
                    .fuelType(t.getFuelType())
                    .currentVolumeLiters(t.getCurrentVolumeLiters())
                    .adjustedDailyBurnLiters(adjustedDailyBurn)
                    .estimatedDaysLeft(Math.round(daysLeft * 10.0) / 10.0)
                    .recommendedRefillLiters(recommended)
                    .build());
        }

        List<RetailerForecastResponse.TrajectoryPoint> trajectory = new ArrayList<>();
        LocalDate today = LocalDate.now();
        BigDecimal d = dieselVol;
        BigDecimal p = petrolVol;
        BigDecimal pp = powerVol;
        for (int day = 0; day < 7; day++) {
            trajectory.add(RetailerForecastResponse.TrajectoryPoint.builder()
                    .date(today.plusDays(day))
                    .dieselLiters(d)
                    .petrolLiters(p)
                    .powerPetrolLiters(pp)
                    .build());
            d = d.subtract(dieselBurn).max(BigDecimal.ZERO);
            p = p.subtract(petrolBurn).max(BigDecimal.ZERO);
            pp = pp.subtract(powerBurn).max(BigDecimal.ZERO);
        }

        // Peak evening burn estimate (~42% concentrated across evening peak hours)
        BigDecimal peakHourOutflow = totalDailySales.multiply(BigDecimal.valueOf(0.42))
                .divide(BigDecimal.valueOf(3), 1, RoundingMode.HALF_UP);

        List<RetailerForecastResponse.HourlyBurnPoint> hourly = List.of(
                new RetailerForecastResponse.HourlyBurnPoint("06 AM", totalDailySales.multiply(BigDecimal.valueOf(0.05)).setScale(1, RoundingMode.HALF_UP)),
                new RetailerForecastResponse.HourlyBurnPoint("10 AM", totalDailySales.multiply(BigDecimal.valueOf(0.11)).setScale(1, RoundingMode.HALF_UP)),
                new RetailerForecastResponse.HourlyBurnPoint("02 PM", totalDailySales.multiply(BigDecimal.valueOf(0.09)).setScale(1, RoundingMode.HALF_UP)),
                new RetailerForecastResponse.HourlyBurnPoint("06 PM", peakHourOutflow),
                new RetailerForecastResponse.HourlyBurnPoint("10 PM", totalDailySales.multiply(BigDecimal.valueOf(0.06)).setScale(1, RoundingMode.HALF_UP))
        );

        return RetailerForecastResponse.builder()
                .stationId(station.getId())
                .stationName(station.getName())
                .scenario(activeScenario)
                .scenarioMultiplier(activeScenario.getMultiplier())
                .modelNote("Baseline consumption projection (Python ML service integrates in Phase 2)")
                .predictedZeroFuelHours(tanks.isEmpty() ? 0.0 : minHoursToEmpty)
                .criticalTankName(criticalTankName)
                .peakHourOutflowLiters(peakHourOutflow)
                .tankerInflowRequiredLiters(totalInflowRequired)
                .depletionTrajectory(trajectory)
                .hourlyBurnProfile(hourly)
                .tankForecasts(tankForecasts)
                .build();
    }

    @Override
    @Transactional(readOnly = true)
    public List<DispensingPointResponse> getDispensingPoints(UUID stationId) {
        StationEntity station = retailerScopeHelper.resolveAccessibleStation(stationId, null);
        return dispensingPointRepository.findAllByStationIdAndTenantIdAndIsDeletedFalse(station.getId(), station.getTenantId())
                .stream().map(this::toDispensingPointResponse).toList();
    }

    @Override
    @Transactional
    public DispensingPointResponse createDispensingPoint(UUID stationId, DispensingPointRequest request) {
        StationEntity station = retailerScopeHelper.resolveAccessibleStation(stationId, null);
        String tenantId = station.getTenantId();
        FuelTankEntity tank = fuelTankRepository.findByIdAndDistributorIdAndTenantId(
                        request.getTankId(), station.getDistributor().getId(), tenantId)
                .orElseThrow(() -> new ResourceNotFoundException("Tank not found with id: " + request.getTankId()));

        if (!tank.getStation().getId().equals(station.getId())) {
            throw new BusinessValidationException("Tank does not belong to the specified station");
        }

        DispensingPointEntity point = DispensingPointEntity.builder()
                .station(station)
                .tank(tank)
                .pointCode(request.getPointCode().trim().toUpperCase())
                .name(request.getName().trim())
                .dispensingUnitName(request.getDispensingUnitName())
                .fuelType(tank.getFuelType())
                .currentTotalizerLiters(request.getInitialTotalizerLiters() != null ? request.getInitialTotalizerLiters() : BigDecimal.ZERO)
                .isActive(true)
                .tenantId(tenantId)
                .build();
        pumpService.linkPump(point);
        return toDispensingPointResponse(dispensingPointRepository.save(point));
    }

    @Override
    @Transactional
    public DispensingPointResponse updateDispensingPoint(UUID stationId, UUID pointId, DispensingPointRequest request) {
        StationEntity station = retailerScopeHelper.resolveAccessibleStation(stationId, null);
        String tenantId = station.getTenantId();
        DispensingPointEntity point = dispensingPointRepository
                .findByIdAndStationIdAndTenantIdAndIsDeletedFalse(pointId, station.getId(), tenantId)
                .orElseThrow(() -> new ResourceNotFoundException("Dispensing point/nozzle not found with id: " + pointId));

        if (request.getTankId() != null && !request.getTankId().equals(point.getTank().getId())) {
            FuelTankEntity tank = fuelTankRepository.findByIdAndDistributorIdAndTenantId(
                            request.getTankId(), station.getDistributor().getId(), tenantId)
                    .orElseThrow(() -> new ResourceNotFoundException("Tank not found with id: " + request.getTankId()));
            if (!tank.getStation().getId().equals(station.getId())) {
                throw new BusinessValidationException("Tank does not belong to the specified station");
            }
            point.setTank(tank);
            point.setFuelType(tank.getFuelType());
        }
        if (request.getPointCode() != null && !request.getPointCode().isBlank()) {
            point.setPointCode(request.getPointCode().trim().toUpperCase());
        }
        if (request.getName() != null && !request.getName().isBlank()) {
            point.setName(request.getName().trim());
        }
        if (request.getDispensingUnitName() != null) {
            point.setDispensingUnitName(request.getDispensingUnitName().trim());
            pumpService.linkPump(point);
        }
        return toDispensingPointResponse(dispensingPointRepository.save(point));
    }

    @Override
    @Transactional
    public DispensingPointResponse updateDispensingPointStatus(UUID stationId, UUID pointId, StatusUpdateRequest request) {
        StationEntity station = retailerScopeHelper.resolveAccessibleStation(stationId, null);
        DispensingPointEntity point = dispensingPointRepository
                .findByIdAndStationIdAndTenantIdAndIsDeletedFalse(pointId, station.getId(), station.getTenantId())
                .orElseThrow(() -> new ResourceNotFoundException("Dispensing point/nozzle not found with id: " + pointId));
        point.setActive(request.getIsActive());
        return toDispensingPointResponse(dispensingPointRepository.save(point));
    }

    @Override
    @Transactional
    public FuelTankResponse configureTankNozzles(UUID stationId, UUID tankId, ConfigureTankNozzlesRequest request) {
        StationEntity station = retailerScopeHelper.resolveAccessibleStation(stationId, null);
        FuelTankEntity tank = fuelTankRepository.findByIdAndDistributorIdAndTenantId(
                        tankId, station.getDistributor().getId(), station.getTenantId())
                .orElseThrow(() -> new ResourceNotFoundException("Tank not found with id: " + tankId));
        if (!tank.getStation().getId().equals(station.getId())) {
            throw new BusinessValidationException("Tank does not belong to the specified station");
        }
        return stationTankService.configureTankNozzlesInternal(tank, request);
    }

    @Override
    @Transactional
    public TankSensorReadingResponse recordSensorReading(UUID tankId, SensorReadingRequest request) {
        FuelTankEntity tank = fuelTankRepository.findById(tankId)
                .filter(t -> !t.isDeleted())
                .orElseThrow(() -> new ResourceNotFoundException("Tank not found with id: " + tankId));
        retailerScopeHelper.resolveAccessibleStation(tank.getStation().getId(), null);
        return stationTankService.recordSensorReadingInternal(tank, request);
    }

    @Override
    @Transactional(readOnly = true)
    public List<TankSensorReadingResponse> getSensorHistory(UUID stationId, UUID tankId) {
        StationEntity station = retailerScopeHelper.resolveAccessibleStation(stationId, null);
        FuelTankEntity tank = fuelTankRepository.findByIdAndDistributorIdAndTenantId(
                        tankId, station.getDistributor().getId(), station.getTenantId())
                .orElseThrow(() -> new ResourceNotFoundException("Tank not found with id: " + tankId));
        return stationTankService.getSensorHistoryInternal(tank);
    }

    @Override
    @Transactional(readOnly = true)
    public List<RefillOrderResponse> getMyRefillOrders(UUID retailerId) {
        RetailerEntity retailer = retailerScopeHelper.resolveRetailer(retailerId);
        return refillOrderRepository
                .findAllByRetailerIdAndTenantIdAndIsDeletedFalseOrderByCreatedAtDesc(retailer.getId(), retailer.getTenantId())
                .stream().map(refillOrderService::toResponse).toList();
    }

    @Override
    @Transactional
    public RefillOrderResponse requestRefill(UUID retailerId, CreateRefillOrderRequest request) {
        RetailerEntity retailer = retailerScopeHelper.resolveRetailer(retailerId);
        StationEntity station = retailerScopeHelper.resolveAccessibleStation(request.getStationId(), retailer.getId());
        return refillOrderService.createOrderInternal(station.getDistributor(), station, request);
    }

    @Override
    @Transactional
    public RefillOrderResponse updateRefillRequest(UUID retailerId, UUID orderId, CreateRefillOrderRequest request) {
        RetailerEntity retailer = retailerScopeHelper.resolveRetailer(retailerId);
        RefillOrderEntity order = refillOrderRepository
                .findByIdAndDistributorIdAndTenantIdAndIsDeletedFalse(
                        orderId, retailer.getDistributor().getId(), retailer.getTenantId())
                .orElseThrow(() -> new ResourceNotFoundException("Refill order not found with id: " + orderId));
        if (!order.getRetailer().getId().equals(retailer.getId())) {
            throw new UnauthorizedAccessException("Cannot edit another retailer's refill request");
        }
        if (order.getStatus() != RefillOrderStatus.RETAILER_REQUEST) {
            throw new BusinessValidationException("Only unconfirmed RETAILER_REQUEST orders can be edited");
        }
        if (request.getRequestedQuantityLiters() != null) {
            order.setRequestedQuantityLiters(request.getRequestedQuantityLiters());
            order.setApprovedQuantityLiters(request.getRequestedQuantityLiters());
        }
        if (request.getUrgency() != null) order.setUrgency(request.getUrgency());
        if (request.getScheduledDate() != null) order.setScheduledDate(request.getScheduledDate());
        if (request.getNotes() != null) order.setNotes(request.getNotes());
        return refillOrderService.toResponse(refillOrderRepository.save(order));
    }

    @Override
    @Transactional
    public RefillOrderResponse confirmDelivery(UUID retailerId, UUID orderId, DecantRefillOrderRequest request) {
        RetailerEntity retailer = retailerScopeHelper.resolveRetailer(retailerId);
        RefillOrderEntity order = refillOrderRepository
                .findByIdAndDistributorIdAndTenantIdAndIsDeletedFalse(
                        orderId, retailer.getDistributor().getId(), retailer.getTenantId())
                .orElseThrow(() -> new ResourceNotFoundException("Refill order not found with id: " + orderId));
        if (!order.getRetailer().getId().equals(retailer.getId())) {
            throw new UnauthorizedAccessException("Cannot confirm delivery for another retailer's order");
        }
        RefillOrderResponse response = refillOrderService.decantOrderInternal(order, request);

        if (order.getTank() != null) {
            FuelTankEntity tank = fuelTankRepository.findById(order.getTank().getId()).orElse(null);
            if (tank != null) {
                ledgerRepository.save(InventoryLedgerEntryEntity.builder()
                        .station(order.getStation())
                        .tank(tank)
                        .movementType(LedgerMovementType.DELIVERY_RECEIPT)
                        .quantityDeltaLiters(request.getDeliveredQuantityLiters())
                        .balanceAfterLiters(tank.getCurrentVolumeLiters())
                        .referenceId(order.getId())
                        .notes("Confirmed delivery receipt " + order.getOrderCode())
                        .occurredAt(Instant.now())
                        .tenantId(order.getTenantId())
                        .build());
            }
        }
        return response;
    }

    @Override
    @Transactional(readOnly = true)
    public DisputeDashboardResponse getMyDisputes(
            UUID retailerId, DisputeCategory category, DisputeStatus status, String search) {
        RetailerEntity retailer = retailerScopeHelper.resolveRetailer(retailerId);
        List<DisputeTicketEntity> all = disputeTicketRepository
                .findAllByRetailerIdAndTenantIdAndIsDeletedFalseOrderByCreatedAtDesc(
                        retailer.getId(), retailer.getTenantId());
        return disputeTicketService.buildDisputeDashboard(all, category, status, search);
    }

    @Override
    @Transactional
    public DisputeTicketResponse raiseDispute(UUID retailerId, CreateDisputeRequest request) {
        RetailerEntity retailer = retailerScopeHelper.resolveRetailer(retailerId);
        StationEntity station = retailerScopeHelper.resolveAccessibleStation(request.getStationId(), retailer.getId());
        return disputeTicketService.createDisputeForStation(station, request);
    }

    @Override
    @Transactional(readOnly = true)
    public List<OperationalAlertResponse> getStationAlerts(UUID retailerId, Boolean resolved) {
        RetailerEntity retailer = retailerScopeHelper.resolveRetailer(retailerId);
        String tenantId = retailer.getTenantId();
        List<UUID> stationIds = stationRepository
                .findAllByRetailerIdAndTenantIdAndIsDeletedFalse(retailer.getId(), tenantId)
                .stream().map(StationEntity::getId).toList();
        if (stationIds.isEmpty()) {
            return List.of();
        }
        return operationalAlertRepository.findAllByStationIdInAndTenantIdAndIsDeletedFalseOrderByCreatedAtDesc(stationIds, tenantId)
                .stream()
                .filter(a -> resolved == null || a.isResolved() == resolved)
                .map(a -> OperationalAlertResponse.builder()
                        .id(a.getId())
                        .stationId(a.getStation().getId())
                        .stationName(a.getStation().getName())
                        .tankId(a.getTank() != null ? a.getTank().getId() : null)
                        .tankName(a.getTank() != null ? a.getTank().getTankName() : null)
                        .category(a.getCategory())
                        .severity(a.getSeverity())
                        .channel(a.getChannel())
                        .title(a.getTitle())
                        .message(a.getMessage())
                        .resolved(a.isResolved())
                        .createdAt(a.getCreatedAt())
                        .resolvedAt(a.getResolvedAt())
                        .build())
                .toList();
    }

    @Override
    @Transactional
    public OperationalAlertResponse resolveStationAlert(UUID retailerId, UUID alertId) {
        RetailerEntity retailer = retailerScopeHelper.resolveRetailer(retailerId);
        OperationalAlertEntity alert = operationalAlertRepository.findById(alertId)
                .filter(a -> !a.isDeleted())
                .orElseThrow(() -> new ResourceNotFoundException("Alert not found with id: " + alertId));
        retailerScopeHelper.resolveAccessibleStation(alert.getStation().getId(), retailer.getId());
        alert.setResolved(true);
        alert.setResolvedAt(Instant.now());
        OperationalAlertEntity saved = operationalAlertRepository.save(alert);
        return OperationalAlertResponse.builder()
                .id(saved.getId())
                .stationId(saved.getStation().getId())
                .stationName(saved.getStation().getName())
                .tankId(saved.getTank() != null ? saved.getTank().getId() : null)
                .tankName(saved.getTank() != null ? saved.getTank().getTankName() : null)
                .category(saved.getCategory())
                .severity(saved.getSeverity())
                .channel(saved.getChannel())
                .title(saved.getTitle())
                .message(saved.getMessage())
                .resolved(saved.isResolved())
                .createdAt(saved.getCreatedAt())
                .resolvedAt(saved.getResolvedAt())
                .build();
    }

    @Override
    @Transactional(readOnly = true)
    public List<InventoryLedgerResponse> getTankLedger(UUID stationId, UUID tankId) {
        StationEntity station = retailerScopeHelper.resolveAccessibleStation(stationId, null);
        return ledgerRepository.findAllByTankIdAndTenantIdAndIsDeletedFalseOrderByOccurredAtDesc(tankId, station.getTenantId())
                .stream()
                .map(e -> InventoryLedgerResponse.builder()
                        .id(e.getId())
                        .stationId(e.getStation().getId())
                        .tankId(e.getTank().getId())
                        .tankName(e.getTank().getTankName())
                        .movementType(e.getMovementType())
                        .quantityDeltaLiters(e.getQuantityDeltaLiters())
                        .balanceAfterLiters(e.getBalanceAfterLiters())
                        .referenceId(e.getReferenceId())
                        .notes(e.getNotes())
                        .occurredAt(e.getOccurredAt())
                        .build())
                .toList();
    }

    @Override
    @Transactional
    public PhysicalReconciliationResponse recordReconciliation(UUID stationId, PhysicalReconciliationRequest request) {
        StationEntity station = retailerScopeHelper.resolveAccessibleStation(stationId, null);
        String tenantId = station.getTenantId();
        FuelTankEntity tank = fuelTankRepository.findByIdAndDistributorIdAndTenantId(
                        request.getTankId(), station.getDistributor().getId(), tenantId)
                .orElseThrow(() -> new ResourceNotFoundException("Tank not found with id: " + request.getTankId()));

        if (!tank.getStation().getId().equals(station.getId())) {
            throw new BusinessValidationException("Tank does not belong to the specified station");
        }
        if (request.getMeasuredDipLiters().signum() < 0 || request.getMeasuredDipLiters().compareTo(tank.getCapacityLiters()) > 0) {
            throw new BusinessValidationException("Measured dip must be between 0 and tank capacity");
        }

        BigDecimal calculated = tank.getCurrentVolumeLiters();
        BigDecimal variance = request.getMeasuredDipLiters().subtract(calculated);
        String status = variance.abs().compareTo(BigDecimal.valueOf(50)) <= 0 ? "MATCHED" : "INVESTIGATE";

        PhysicalReconciliationEntity saved = reconciliationRepository.save(PhysicalReconciliationEntity.builder()
                .station(station)
                .tank(tank)
                .calculatedVolumeLiters(calculated)
                .measuredDipLiters(request.getMeasuredDipLiters())
                .varianceLiters(variance)
                .status(status)
                .notes(request.getNotes())
                .recordedByUserId(SecurityContextUtils.getUserId())
                .measuredAt(Instant.now())
                .tenantId(tenantId)
                .build());

        return toReconciliationResponse(saved);
    }

    @Override
    @Transactional(readOnly = true)
    public List<PhysicalReconciliationResponse> getReconciliations(UUID stationId) {
        StationEntity station = retailerScopeHelper.resolveAccessibleStation(stationId, null);
        return reconciliationRepository
                .findAllByStationIdAndTenantIdAndIsDeletedFalseOrderByMeasuredAtDesc(station.getId(), station.getTenantId())
                .stream().map(this::toReconciliationResponse).toList();
    }

    private DispensingPointResponse toDispensingPointResponse(DispensingPointEntity p) {
        return DispensingPointResponse.builder()
                .id(p.getId())
                .stationId(p.getStation().getId())
                .stationName(p.getStation().getName())
                .tankId(p.getTank().getId())
                .tankName(p.getTank().getTankName())
                .pointCode(p.getPointCode())
                .name(p.getName())
                .dispensingUnitName(p.getDispensingUnitName())
                .pumpId(p.getPump() != null ? p.getPump().getId() : null)
                .pumpCode(p.getPump() != null ? p.getPump().getPumpCode() : null)
                .fuelType(p.getFuelType())
                .currentTotalizerLiters(p.getCurrentTotalizerLiters())
                .isActive(p.isActive())
                .build();
    }

    private PhysicalReconciliationResponse toReconciliationResponse(PhysicalReconciliationEntity r) {
        return PhysicalReconciliationResponse.builder()
                .id(r.getId())
                .stationId(r.getStation().getId())
                .tankId(r.getTank().getId())
                .tankName(r.getTank().getTankName())
                .calculatedVolumeLiters(r.getCalculatedVolumeLiters())
                .measuredDipLiters(r.getMeasuredDipLiters())
                .varianceLiters(r.getVarianceLiters())
                .status(r.getStatus())
                .notes(r.getNotes())
                .recordedByUserId(r.getRecordedByUserId())
                .measuredAt(r.getMeasuredAt())
                .build();
    }
}
