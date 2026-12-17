package org.enggis.fuelcast.service.service.impl;

import lombok.RequiredArgsConstructor;
import org.enggis.fuelcast.service.dto.response.DistributorDashboardResponse;
import org.enggis.fuelcast.service.dto.response.OperationalAlertResponse;
import org.enggis.fuelcast.service.entity.*;
import org.enggis.fuelcast.service.enums.FuelType;
import org.enggis.fuelcast.service.enums.RefillOrderStatus;
import org.enggis.fuelcast.service.enums.TankRiskStatus;
import org.enggis.fuelcast.service.exception.ResourceNotFoundException;
import org.enggis.fuelcast.service.repository.*;
import org.enggis.fuelcast.service.service.DistributorDashboardService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.time.LocalDate;
import java.util.*;

@Service
@RequiredArgsConstructor
public class DistributorDashboardServiceImpl implements DistributorDashboardService {

    private final DistributorScopeHelper scopeHelper;
    private final StationRepository stationRepository;
    private final FuelTankRepository fuelTankRepository;
    private final RefillOrderRepository refillOrderRepository;
    private final OperationalAlertRepository operationalAlertRepository;
    private final StationTankServiceImpl stationTankService;

    @Override
    @Transactional(readOnly = true)
    public DistributorDashboardResponse getDashboard(UUID distributorId) {
        DistributorEntity distributor = scopeHelper.resolveDistributor(distributorId);
        String tenantId = distributor.getTenantId();

        List<StationEntity> stations = stationRepository
                .findAllByDistributorIdAndTenantIdAndIsDeletedFalse(distributor.getId(), tenantId);
        List<FuelTankEntity> tanks = fuelTankRepository
                .findAllByDistributorIdAndTenantId(distributor.getId(), tenantId);
        List<RefillOrderEntity> orders = refillOrderRepository
                .findAllByDistributorIdAndTenantIdAndIsDeletedFalseOrderByCreatedAtDesc(distributor.getId(), tenantId);

        long activeTelemetryStations = stations.stream().filter(StationEntity::isTelemetryActive).count();

        Map<UUID, TankRiskStatus> stationWorstRisk = new HashMap<>();
        BigDecimal totalCapacity = BigDecimal.ZERO;
        BigDecimal totalBuffer = BigDecimal.ZERO;
        double daysSum = 0.0;

        BigDecimal petrolCurrent = BigDecimal.ZERO;
        BigDecimal powerPetrolCurrent = BigDecimal.ZERO;
        BigDecimal dieselCurrent = BigDecimal.ZERO;
        BigDecimal petrolSales = BigDecimal.ZERO;
        BigDecimal powerPetrolSales = BigDecimal.ZERO;
        BigDecimal dieselSales = BigDecimal.ZERO;

        List<DistributorDashboardResponse.UrgentPumpItem> urgentItems = new ArrayList<>();

        for (FuelTankEntity t : tanks) {
            totalCapacity = totalCapacity.add(t.getCapacityLiters());
            totalBuffer = totalBuffer.add(t.getMinSafeBufferLiters());
            double daysLeft = t.computeDaysLeft();
            daysSum += daysLeft;

            TankRiskStatus risk = t.computeRiskStatus();
            UUID stId = t.getStation().getId();
            TankRiskStatus prev = stationWorstRisk.getOrDefault(stId, TankRiskStatus.SAFE);
            if (risk == TankRiskStatus.AT_RISK || (risk == TankRiskStatus.ORDER_SOON && prev == TankRiskStatus.SAFE)) {
                stationWorstRisk.put(stId, risk);
            } else {
                stationWorstRisk.putIfAbsent(stId, prev);
            }

            if (t.getFuelType() == FuelType.PETROL) {
                petrolCurrent = petrolCurrent.add(t.getCurrentVolumeLiters());
                petrolSales = petrolSales.add(t.getAvgDailySalesLiters());
            } else if (t.getFuelType() == FuelType.POWER_PETROL) {
                powerPetrolCurrent = powerPetrolCurrent.add(t.getCurrentVolumeLiters());
                powerPetrolSales = powerPetrolSales.add(t.getAvgDailySalesLiters());
            } else {
                dieselCurrent = dieselCurrent.add(t.getCurrentVolumeLiters());
                dieselSales = dieselSales.add(t.getAvgDailySalesLiters());
            }

            if (risk == TankRiskStatus.AT_RISK || risk == TankRiskStatus.ORDER_SOON) {
                String loc = String.join(", ", Arrays.stream(new String[]{t.getStation().getAddress(), t.getStation().getCity()})
                        .filter(Objects::nonNull).filter(s -> !s.isBlank()).toList());
                urgentItems.add(DistributorDashboardResponse.UrgentPumpItem.builder()
                        .stationId(stId)
                        .stationName(t.getStation().getName())
                        .location(loc)
                        .tankId(t.getId())
                        .tankName(t.getTankName())
                        .fuelType(t.getFuelType())
                        .currentVolumeLiters(t.getCurrentVolumeLiters())
                        .capacityLiters(t.getCapacityLiters())
                        .daysLeft(daysLeft)
                        .deliveryLeadDays(t.getStation().getDeliveryLeadDays())
                        .riskStatus(risk)
                        .build());
            }
        }

        urgentItems.sort(Comparator.comparingDouble(DistributorDashboardResponse.UrgentPumpItem::getDaysLeft));

        long safeStations = stations.stream().filter(s -> stationWorstRisk.getOrDefault(s.getId(), TankRiskStatus.SAFE) == TankRiskStatus.SAFE).count();
        long orderSoonStations = stations.stream().filter(s -> stationWorstRisk.get(s.getId()) == TankRiskStatus.ORDER_SOON).count();
        long atRiskStations = stations.stream().filter(s -> stationWorstRisk.get(s.getId()) == TankRiskStatus.AT_RISK).count();
        long totalSt = Math.max(stations.size(), 1);

        LocalDate today = LocalDate.now();
        LocalDate weekEnd = today.plusDays(7);
        List<RefillOrderEntity> weekOrders = orders.stream()
                .filter(o -> o.getStatus() != RefillOrderStatus.REJECTED && o.getStatus() != RefillOrderStatus.CANCELLED)
                .filter(o -> o.getScheduledDate() != null && !o.getScheduledDate().isBefore(today.minusDays(1)) && !o.getScheduledDate().isAfter(weekEnd))
                .toList();
        BigDecimal weekLiters = weekOrders.stream()
                .map(o -> o.getApprovedQuantityLiters() != null ? o.getApprovedQuantityLiters() : o.getRequestedQuantityLiters())
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        long weekTankers = weekOrders.stream()
                .map(RefillOrderEntity::getAssignedTanker)
                .filter(Objects::nonNull)
                .map(TankerEntity::getId)
                .distinct()
                .count();

        // Build 14-day projection baseline using actual tank stock, daily consumption, and scheduled refills
        Map<LocalDate, Map<FuelType, BigDecimal>> inflows = new HashMap<>();
        for (RefillOrderEntity o : orders) {
            if (o.getScheduledDate() != null && o.getStatus() != RefillOrderStatus.REJECTED && o.getStatus() != RefillOrderStatus.CANCELLED && o.getStatus() != RefillOrderStatus.DELIVERED) {
                BigDecimal qty = o.getApprovedQuantityLiters() != null ? o.getApprovedQuantityLiters() : o.getRequestedQuantityLiters();
                inflows.computeIfAbsent(o.getScheduledDate(), k -> new EnumMap<>(FuelType.class))
                        .merge(o.getFuelType(), qty, BigDecimal::add);
            }
        }

        List<DistributorDashboardResponse.ForecastSeriesPoint> series = new ArrayList<>();
        BigDecimal p = petrolCurrent;
        BigDecimal pp = powerPetrolCurrent;
        BigDecimal d = dieselCurrent;
        for (int i = 0; i < 14; i++) {
            LocalDate date = today.plusDays(i);
            Map<FuelType, BigDecimal> dayInflow = inflows.getOrDefault(date, Map.of());
            BigDecimal pIn = dayInflow.getOrDefault(FuelType.PETROL, BigDecimal.ZERO);
            BigDecimal ppIn = dayInflow.getOrDefault(FuelType.POWER_PETROL, BigDecimal.ZERO);
            BigDecimal dIn = dayInflow.getOrDefault(FuelType.DIESEL, BigDecimal.ZERO);
            if (i > 0) {
                p = p.subtract(petrolSales).add(pIn).max(BigDecimal.ZERO);
                pp = pp.subtract(powerPetrolSales).add(ppIn).max(BigDecimal.ZERO);
                d = d.subtract(dieselSales).add(dIn).max(BigDecimal.ZERO);
            }
            series.add(DistributorDashboardResponse.ForecastSeriesPoint.builder()
                    .date(date)
                    .petrolLiters(p)
                    .powerPetrolLiters(pp)
                    .dieselLiters(d)
                    .scheduledInflowLiters(pIn.add(ppIn).add(dIn))
                    .build());
        }

        List<OperationalAlertResponse> alerts = operationalAlertRepository
                .findAllByDistributorIdAndTenantIdAndResolvedFalseAndIsDeletedFalseOrderByCreatedAtDesc(distributor.getId(), tenantId)
                .stream().limit(5).map(this::toAlertResponse).toList();

        double avgDays = tanks.isEmpty() ? 0.0 : BigDecimal.valueOf(daysSum / tanks.size()).setScale(1, RoundingMode.HALF_UP).doubleValue();

        return DistributorDashboardResponse.builder()
                .distributorName(distributor.getName())
                .totalMonitoredStations(stations.size())
                .activeTelemetryStations(activeTelemetryStations)
                .pumpsAtRiskCount(atRiskStations)
                .refillsThisWeekCount(weekOrders.size())
                .refillsThisWeekLiters(weekLiters)
                .refillsThisWeekTankers(weekTankers)
                .avgTankDaysLeft(avgDays)
                .totalNetworkCapacityLiters(totalCapacity)
                .totalBufferThresholdLiters(totalBuffer)
                .riskBreakdown(DistributorDashboardResponse.RiskStatusBreakdown.builder()
                        .safeCount(safeStations)
                        .safePercent(Math.round(safeStations * 1000.0 / totalSt) / 10.0)
                        .orderSoonCount(orderSoonStations)
                        .orderSoonPercent(Math.round(orderSoonStations * 1000.0 / totalSt) / 10.0)
                        .atRiskCount(atRiskStations)
                        .atRiskPercent(Math.round(atRiskStations * 1000.0 / totalSt) / 10.0)
                        .build())
                .forecastSeries(series)
                .urgentPumps(urgentItems)
                .recentAlerts(alerts)
                .build();
    }

    @Override
    @Transactional
    public DistributorDashboardResponse refreshDips(UUID distributorId) {
        DistributorEntity distributor = scopeHelper.resolveDistributor(distributorId);
        List<FuelTankEntity> tanks = fuelTankRepository
                .findAllByDistributorIdAndTenantId(distributor.getId(), distributor.getTenantId());
        Instant now = Instant.now();
        for (FuelTankEntity t : tanks) {
            t.setLastDipSyncAt(now);
            fuelTankRepository.save(t);
            stationTankService.evaluateAndCreateAlertIfNeeded(t);
        }
        return getDashboard(distributor.getId());
    }

    @Override
    @Transactional(readOnly = true)
    public List<OperationalAlertResponse> getAlerts(UUID distributorId, Boolean resolved) {
        DistributorEntity distributor = scopeHelper.resolveDistributor(distributorId);
        List<OperationalAlertEntity> list = Boolean.FALSE.equals(resolved)
                ? operationalAlertRepository.findAllByDistributorIdAndTenantIdAndResolvedFalseAndIsDeletedFalseOrderByCreatedAtDesc(
                        distributor.getId(), distributor.getTenantId())
                : operationalAlertRepository.findAllByDistributorIdAndTenantIdAndIsDeletedFalseOrderByCreatedAtDesc(
                        distributor.getId(), distributor.getTenantId());
        return list.stream().map(this::toAlertResponse).toList();
    }

    @Override
    @Transactional
    public OperationalAlertResponse resolveAlert(UUID distributorId, UUID alertId) {
        DistributorEntity distributor = scopeHelper.resolveDistributor(distributorId);
        OperationalAlertEntity alert = operationalAlertRepository
                .findByIdAndDistributorIdAndTenantIdAndIsDeletedFalse(alertId, distributor.getId(), distributor.getTenantId())
                .orElseThrow(() -> new ResourceNotFoundException("Alert not found with id: " + alertId));
        alert.setResolved(true);
        alert.setResolvedAt(Instant.now());
        return toAlertResponse(operationalAlertRepository.save(alert));
    }

    private OperationalAlertResponse toAlertResponse(OperationalAlertEntity a) {
        return OperationalAlertResponse.builder()
                .id(a.getId())
                .stationId(a.getStation().getId())
                .stationName(a.getStation().getName())
                .tankId(a.getTank() != null ? a.getTank().getId() : null)
                .tankName(a.getTank() != null ? a.getTank().getTankName() : null)
                .severity(a.getSeverity())
                .channel(a.getChannel())
                .title(a.getTitle())
                .message(a.getMessage())
                .resolved(a.isResolved())
                .createdAt(a.getCreatedAt())
                .resolvedAt(a.getResolvedAt())
                .build();
    }
}

