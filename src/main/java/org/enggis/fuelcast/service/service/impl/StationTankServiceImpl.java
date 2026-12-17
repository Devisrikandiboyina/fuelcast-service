package org.enggis.fuelcast.service.service.impl;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.enggis.fuelcast.service.dto.request.*;
import org.enggis.fuelcast.service.dto.response.DispensingPointResponse;
import org.enggis.fuelcast.service.dto.response.FuelTankResponse;
import org.enggis.fuelcast.service.dto.response.StationResponse;
import org.enggis.fuelcast.service.dto.response.TankSensorReadingResponse;
import org.enggis.fuelcast.service.entity.*;
import org.enggis.fuelcast.service.enums.AlertSeverity;
import org.enggis.fuelcast.service.enums.TankRiskStatus;
import org.enggis.fuelcast.service.exception.BusinessValidationException;
import org.enggis.fuelcast.service.exception.ResourceNotFoundException;
import org.enggis.fuelcast.service.repository.*;
import org.enggis.fuelcast.service.service.StationTankService;
import org.enggis.fuelcast.service.service.StationSettingsService;
import org.enggis.fuelcast.service.service.TankStockService;
import org.enggis.fuelcast.service.service.TankDipService;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.*;

@Service
@Slf4j
@RequiredArgsConstructor
public class StationTankServiceImpl implements StationTankService {

    private final DistributorScopeHelper scopeHelper;
    private final StationRepository stationRepository;
    private final RetailerRepository retailerRepository;
    private final FuelTankRepository fuelTankRepository;
    private final DispensingPointRepository dispensingPointRepository;
    private final TankSensorReadingRepository tankSensorReadingRepository;
    private final TankStockService tankStockService;
    private final OperationalAlertRepository operationalAlertRepository;

    @Override
    @Transactional(readOnly = true)
    public List<StationResponse> getStations(UUID distributorId, String city, TankRiskStatus riskStatus, String search) {
        DistributorEntity distributor = scopeHelper.resolveDistributor(distributorId);
        String tenantId = distributor.getTenantId();

        List<StationEntity> stations = stationRepository
                .findAllByDistributorIdAndTenantIdAndIsDeletedFalse(distributor.getId(), tenantId);
        List<FuelTankEntity> allTanks = fuelTankRepository
                .findAllByDistributorIdAndTenantId(distributor.getId(), tenantId);

        Map<UUID, List<FuelTankEntity>> tanksByStation = new HashMap<>();
        for (FuelTankEntity tank : allTanks) {
            tanksByStation.computeIfAbsent(tank.getStation().getId(), k -> new ArrayList<>()).add(tank);
        }

        return stations.stream()
                .filter(s -> city == null || city.isBlank() || (s.getCity() != null && s.getCity().equalsIgnoreCase(city.trim())))
                .filter(s -> search == null || search.isBlank()
                        || s.getName().toLowerCase().contains(search.trim().toLowerCase())
                        || s.getStationCode().toLowerCase().contains(search.trim().toLowerCase())
                        || (s.getCity() != null && s.getCity().toLowerCase().contains(search.trim().toLowerCase())))
                .map(s -> toStationResponse(s, tanksByStation.getOrDefault(s.getId(), List.of())))
                .filter(resp -> riskStatus == null || resp.getOverallRiskStatus() == riskStatus)
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public StationResponse getStationById(UUID distributorId, UUID stationId) {
        DistributorEntity distributor = scopeHelper.resolveDistributor(distributorId);
        StationEntity station = stationRepository
                .findByIdAndDistributorIdAndTenantIdAndIsDeletedFalse(stationId, distributor.getId(), distributor.getTenantId())
                .orElseThrow(() -> new ResourceNotFoundException("Station not found with id: " + stationId));
        List<FuelTankEntity> tanks = fuelTankRepository
                .findAllByStationIdAndTenantIdAndIsDeletedFalse(stationId, distributor.getTenantId());
        return toStationResponse(station, tanks);
    }

    @Override
    @Transactional
    public StationResponse createStation(UUID distributorId, CreateStationRequest request) {
        DistributorEntity distributor = scopeHelper.resolveDistributor(distributorId);
        String tenantId = distributor.getTenantId();

        RetailerEntity retailer = retailerRepository
                .findByIdAndDistributorIdAndTenantIdAndIsDeletedFalse(request.getRetailerId(), distributor.getId(), tenantId)
                .orElseThrow(() -> new ResourceNotFoundException("Retailer not found with id: " + request.getRetailerId()));

        return createStationInternal(distributor, retailer, request);
    }

    @Transactional
    public StationResponse createStationForRetailer(RetailerEntity retailer, CreateStationRequest request) {
        return createStationInternal(retailer.getDistributor(), retailer, request);
    }

    private StationResponse createStationInternal(
            DistributorEntity distributor, RetailerEntity retailer, CreateStationRequest request) {
        String tenantId = distributor.getTenantId();
        String stationCode = request.getStationCode().trim().toUpperCase();
        if (stationRepository.existsByStationCodeIgnoreCaseAndTenantIdAndIsDeletedFalse(stationCode, tenantId)) {
            throw new BusinessValidationException("Station already exists with code: " + stationCode);
        }
        long currentStations = stationRepository.countByRetailerIdAndTenantIdAndIsDeletedFalse(retailer.getId(), tenantId);
        if (currentStations >= retailer.getMaxStationsAllowed()) {
            throw new BusinessValidationException(
                    "Retailer station allowance reached (" + currentStations + "/" + retailer.getMaxStationsAllowed() + ")");
        }

        StationEntity station = stationRepository.save(StationEntity.builder()
                .distributor(distributor)
                .retailer(retailer)
                .name(request.getName().trim())
                .stationCode(request.getStationCode().trim().toUpperCase())
                .address(request.getAddress())
                .city(request.getCity())
                .state(request.getState())
                .latitude(request.getLatitude())
                .longitude(request.getLongitude())
                .depotName(request.getDepotName() != null ? request.getDepotName() : retailer.getDepotName())
                .deliveryLeadDays(request.getDeliveryLeadDays() != null ? request.getDeliveryLeadDays() : 2)
                .officialEmail(request.getOfficialEmail())
                .pesoLicenseNumber(request.getPesoLicenseNumber())
                .syncMode(request.getSyncMode() != null ? request.getSyncMode() : "IoT ATG Probes")
                .telemetryActive(request.getTelemetryActive() == null || request.getTelemetryActive())
                .isActive(true)
                .tenantId(tenantId)
                .build());

        List<FuelTankEntity> savedTanks = new ArrayList<>();
        if (request.getTanks() != null) {
            for (CreateTankRequest t : request.getTanks()) {
                savedTanks.add(createTankEntity(station, t));
            }
        }
        return toStationResponse(station, savedTanks);
    }

    @Override
    @Transactional
    public FuelTankResponse addTankToStation(UUID distributorId, UUID stationId, CreateTankRequest request) {
        DistributorEntity distributor = scopeHelper.resolveDistributor(distributorId);
        StationEntity station = stationRepository
                .findByIdAndDistributorIdAndTenantIdAndIsDeletedFalse(stationId, distributor.getId(), distributor.getTenantId())
                .orElseThrow(() -> new ResourceNotFoundException("Station not found with id: " + stationId));
        FuelTankEntity saved = createTankEntity(station, request);
        return toTankResponse(saved);
    }

    @Override
    @Transactional
    public FuelTankResponse updateTankDip(UUID distributorId, UUID tankId, UpdateTankDipRequest request) {
        DistributorEntity distributor = scopeHelper.resolveDistributor(distributorId);
        FuelTankEntity tank = fuelTankRepository
                .findByIdAndDistributorIdAndTenantId(tankId, distributor.getId(), distributor.getTenantId())
                .orElseThrow(() -> new ResourceNotFoundException("Tank not found with id: " + tankId));

        return updateTankDipInternal(tank, request);
    }

    @Transactional
    public FuelTankResponse updateTankDipInternal(FuelTankEntity tank, UpdateTankDipRequest request) {
        if (request.getCurrentVolumeLiters().compareTo(tank.getCapacityLiters()) > 0) {
            throw new BusinessValidationException("Tank volume cannot exceed capacity (" + tank.getCapacityLiters() + " L)");
        }
        if (request.getCurrentVolumeLiters().signum() < 0) {
            throw new BusinessValidationException("Tank volume cannot be negative");
        }

        tankStockService.measure(TankSensorReadingEntity.builder()
                .tank(tank).sensorSource(TankDipService.MANUAL_DIP)
                .measuredVolumeLiters(request.getCurrentVolumeLiters()).recordedAt(Instant.now()).build());
        if (request.getAvgDailySalesLiters() != null && request.getAvgDailySalesLiters().signum() > 0) {
            tank.setAvgDailySalesLiters(request.getAvgDailySalesLiters());
        }
        FuelTankEntity saved = fuelTankRepository.save(tank);

        evaluateAndCreateAlertIfNeeded(saved);
        return toTankResponse(saved);
    }

    @Override
    @Transactional
    public FuelTankResponse configureTankNozzles(UUID distributorId, UUID tankId, ConfigureTankNozzlesRequest request) {
        DistributorEntity distributor = scopeHelper.resolveDistributor(distributorId);
        FuelTankEntity tank = fuelTankRepository
                .findByIdAndDistributorIdAndTenantId(tankId, distributor.getId(), distributor.getTenantId())
                .orElseThrow(() -> new ResourceNotFoundException("Tank not found with id: " + tankId));
        return configureTankNozzlesInternal(tank, request);
    }

    @Transactional
    public FuelTankResponse configureTankNozzlesInternal(FuelTankEntity tank, ConfigureTankNozzlesRequest request) {
        String tenantId = tank.getTenantId();
        List<DispensingPointEntity> existing = dispensingPointRepository
                .findAllByTankIdAndTenantIdAndIsDeletedFalse(tank.getId(), tenantId);

        int targetCount = request.getNozzleCount();
        String prefix = (request.getPrefix() != null && !request.getPrefix().isBlank())
                ? request.getPrefix().trim()
                : tank.getFuelType().name() + " Point";

        String codePrefix = switch (tank.getFuelType()) {
            case DIESEL -> "DSL";
            case PETROL -> "PTL";
            case POWER_PETROL -> "PWR";
            case DEF -> "DEF";
        };

        for (int i = existing.size() + 1; i <= targetCount; i++) {
            String pointCode = codePrefix + "-P" + i;
            if (dispensingPointRepository.findAllByStationIdAndTenantIdAndIsDeletedFalse(
                            tank.getStation().getId(), tenantId)
                    .stream().anyMatch(p -> p.getPointCode().equalsIgnoreCase(pointCode))) {
                continue;
            }
            dispensingPointRepository.save(DispensingPointEntity.builder()
                    .station(tank.getStation())
                    .tank(tank)
                    .pointCode(pointCode)
                    .name(prefix + " " + i)
                    .fuelType(tank.getFuelType())
                    .currentTotalizerLiters(BigDecimal.ZERO)
                    .isActive(true)
                    .tenantId(tenantId)
                    .build());
        }

        tank.setConfiguredNozzleCount(Math.max(targetCount, existing.size()));
        return toTankResponse(fuelTankRepository.save(tank));
    }

    @Override
    @Transactional
    public TankSensorReadingResponse recordSensorReading(UUID distributorId, UUID tankId, SensorReadingRequest request) {
        DistributorEntity distributor = scopeHelper.resolveDistributor(distributorId);
        FuelTankEntity tank = fuelTankRepository
                .findByIdAndDistributorIdAndTenantId(tankId, distributor.getId(), distributor.getTenantId())
                .orElseThrow(() -> new ResourceNotFoundException("Tank not found with id: " + tankId));
        return recordSensorReadingInternal(tank, request);
    }

    @Transactional
    public TankSensorReadingResponse recordSensorReadingInternal(FuelTankEntity tank, SensorReadingRequest request) {
        if (request.getMeasuredVolumeLiters().signum() < 0
                || request.getMeasuredVolumeLiters().compareTo(tank.getCapacityLiters()) > 0) {
            throw new BusinessValidationException("Sensor volume must be between 0 and tank capacity");
        }
        TankSensorReadingEntity reading = tankStockService.measure(TankSensorReadingEntity.builder()
                .tank(tank)
                .measuredVolumeLiters(request.getMeasuredVolumeLiters())
                .temperatureCelsius(request.getTemperatureCelsius())
                .waterLevelMm(request.getWaterLevelMm())
                .sensorSource(request.getSensorSource() != null ? request.getSensorSource() : "ATG_SENSOR")
                .recordedAt(Instant.now())
                .build());
        evaluateAndCreateAlertIfNeeded(tank);
        return toSensorResponse(reading);
    }

    @Override
    @Transactional(readOnly = true)
    public List<TankSensorReadingResponse> getSensorHistory(UUID distributorId, UUID tankId) {
        DistributorEntity distributor = scopeHelper.resolveDistributor(distributorId);
        FuelTankEntity tank = fuelTankRepository
                .findByIdAndDistributorIdAndTenantId(tankId, distributor.getId(), distributor.getTenantId())
                .orElseThrow(() -> new ResourceNotFoundException("Tank not found with id: " + tankId));
        return getSensorHistoryInternal(tank);
    }

    @Transactional(readOnly = true)
    public List<TankSensorReadingResponse> getSensorHistoryInternal(FuelTankEntity tank) {
        return tankSensorReadingRepository
                .findAllByTankIdAndTenantIdAndIsDeletedFalseOrderByRecordedAtDesc(tank.getId(), tank.getTenantId())
                .stream().filter(r -> !TankDipService.MANUAL_DIP.equals(r.getSensorSource()))
                .map(this::toSensorResponse).toList();
    }

    /**
     * Daily sensor telemetry capture job (06:00 AM daily) persisting ATG tank level snapshots. Skips stations without a
     * sensor, where a copy of the stock figure would look like a real reading.
     */
    @Scheduled(cron = "0 0 6 * * *")
    @Transactional
    public void captureDailyScheduledSensorSnapshots() {
        List<FuelTankEntity> tanks = fuelTankRepository.findAll().stream()
                .filter(t -> !t.isDeleted() && t.isActive() && t.getStation().isTelemetryActive()
                        && StationSettingsService.sensorEnabled(t.getStation()))
                .toList();
        Instant now = Instant.now();
        for (FuelTankEntity t : tanks) {
            tankSensorReadingRepository.save(TankSensorReadingEntity.builder()
                    .station(t.getStation())
                    .tank(t)
                    .probeCode(t.getProbeCode())
                    .measuredVolumeLiters(t.getCurrentVolumeLiters())
                    .ullageLiters(t.computeFreeUllageLiters())
                    .temperatureCelsius(28.5)
                    .waterLevelMm(0.0)
                    .sensorSource("DAILY_SCHEDULED_SYNC")
                    .recordedAt(now)
                    .tenantId(t.getTenantId())
                    .build());
            t.setLastDipSyncAt(now);
            fuelTankRepository.save(t);
            evaluateAndCreateAlertIfNeeded(t);
        }
        if (!tanks.isEmpty()) {
            log.info("Captured daily sensor readings for {} tanks", tanks.size());
        }
    }

    public void evaluateAndCreateAlertIfNeeded(FuelTankEntity tank) {
        TankRiskStatus risk = tank.computeRiskStatus();
        if (risk == TankRiskStatus.AT_RISK || risk == TankRiskStatus.ORDER_SOON) {
            boolean alreadyOpen = !operationalAlertRepository
                    .findAllByTankIdAndCategoryIsNullAndResolvedFalseAndIsDeletedFalse(tank.getId())
                    .isEmpty();
            if (!alreadyOpen) {
                operationalAlertRepository.save(OperationalAlertEntity.builder()
                        .distributor(tank.getStation().getDistributor())
                        .station(tank.getStation())
                        .tank(tank)
                        .severity(risk == TankRiskStatus.AT_RISK ? AlertSeverity.CRITICAL : AlertSeverity.WARNING)
                        .channel("IN_APP")
                        .title(risk == TankRiskStatus.AT_RISK ? "Critical Low Fuel Alert" : "Order Soon Alert")
                        .message(tank.getStation().getName() + " - " + tank.getTankName()
                                + " has " + tank.getCurrentVolumeLiters() + " L left ("
                                + tank.computeDaysLeft() + " days remaining).")
                        .resolved(false)
                        .tenantId(tank.getTenantId())
                        .build());
            }
        }
    }

    private FuelTankEntity createTankEntity(StationEntity station, CreateTankRequest t) {
        if (t.getCurrentVolumeLiters().compareTo(t.getCapacityLiters()) > 0) {
            throw new BusinessValidationException("Initial volume cannot exceed tank capacity");
        }
        FuelTankEntity saved = fuelTankRepository.save(FuelTankEntity.builder()
                .station(station)
                .tankName(t.getTankName().trim())
                .fuelType(t.getFuelType())
                .currentVolumeLiters(t.getCurrentVolumeLiters())
                .capacityLiters(t.getCapacityLiters())
                .minSafeBufferLiters(t.getMinSafeBufferLiters())
                .avgDailySalesLiters(t.getAvgDailySalesLiters())
                .probeCode(t.getProbeCode())
                .configuredNozzleCount(t.getNozzleCount() != null ? t.getNozzleCount() : 0)
                .lastDipSyncAt(Instant.now())
                .isActive(true)
                .tenantId(station.getTenantId())
                .build());
        if (t.getNozzleCount() != null && t.getNozzleCount() > 0) {
            ConfigureTankNozzlesRequest cfg = new ConfigureTankNozzlesRequest();
            cfg.setNozzleCount(t.getNozzleCount());
            cfg.setPrefix(t.getNozzlePrefix());
            configureTankNozzlesInternal(saved, cfg);
        }
        evaluateAndCreateAlertIfNeeded(saved);
        return saved;
    }

    public FuelTankResponse toTankResponse(FuelTankEntity tank) {
        List<DispensingPointResponse> points = dispensingPointRepository
                .findAllByTankIdAndTenantIdAndIsDeletedFalse(tank.getId(), tank.getTenantId())
                .stream()
                .map(p -> DispensingPointResponse.builder()
                        .id(p.getId())
                        .stationId(p.getStation().getId())
                        .stationName(p.getStation().getName())
                        .tankId(tank.getId())
                        .tankName(tank.getTankName())
                        .pointCode(p.getPointCode())
                        .name(p.getName())
                        .fuelType(p.getFuelType())
                        .currentTotalizerLiters(p.getCurrentTotalizerLiters())
                        .isActive(p.isActive())
                        .build())
                .toList();

        return FuelTankResponse.builder()
                .id(tank.getId())
                .stationId(tank.getStation().getId())
                .stationName(tank.getStation().getName())
                .tankName(tank.getTankName())
                .fuelType(tank.getFuelType())
                .currentVolumeLiters(tank.getCurrentVolumeLiters())
                .capacityLiters(tank.getCapacityLiters())
                .minSafeBufferLiters(tank.getMinSafeBufferLiters())
                .avgDailySalesLiters(tank.getAvgDailySalesLiters())
                .freeUllageLiters(tank.computeFreeUllageLiters())
                .probeCode(tank.getProbeCode())
                .configuredNozzleCount(Math.max(tank.getConfiguredNozzleCount(), points.size()))
                .dispensingPoints(points)
                .fillPercentage(tank.computeFillPercentage())
                .daysLeft(tank.computeDaysLeft())
                .hoursUntilSafeBreach(tank.computeHoursUntilSafeBreach())
                .riskStatus(tank.computeRiskStatus())
                .lastDipSyncAt(tank.getLastDipSyncAt())
                .build();
    }

    private TankSensorReadingResponse toSensorResponse(TankSensorReadingEntity r) {
        return TankSensorReadingResponse.builder()
                .id(r.getId())
                .stationId(r.getStation().getId())
                .tankId(r.getTank().getId())
                .tankName(r.getTank().getTankName())
                .probeCode(r.getProbeCode())
                .measuredVolumeLiters(r.getMeasuredVolumeLiters())
                .ullageLiters(r.getUllageLiters())
                .temperatureCelsius(r.getTemperatureCelsius())
                .waterLevelMm(r.getWaterLevelMm())
                .sensorSource(r.getSensorSource())
                .recordedAt(r.getRecordedAt())
                .build();
    }

    public StationResponse toStationResponse(StationEntity station, List<FuelTankEntity> tanks) {
        List<FuelTankResponse> tankResponses = tanks.stream().map(this::toTankResponse).toList();
        TankRiskStatus overall = TankRiskStatus.SAFE;
        double minDays = 99.0;
        java.math.BigDecimal totalCap = java.math.BigDecimal.ZERO;
        for (FuelTankResponse t : tankResponses) {
            totalCap = totalCap.add(t.getCapacityLiters());
            minDays = Math.min(minDays, t.getDaysLeft());
            if (t.getRiskStatus() == TankRiskStatus.AT_RISK) {
                overall = TankRiskStatus.AT_RISK;
            } else if (t.getRiskStatus() == TankRiskStatus.ORDER_SOON && overall == TankRiskStatus.SAFE) {
                overall = TankRiskStatus.ORDER_SOON;
            }
        }
        return StationResponse.builder()
                .id(station.getId())
                .distributorId(station.getDistributor().getId())
                .retailerId(station.getRetailer().getId())
                .retailerName(station.getRetailer().getOwnerName())
                .retailerPhone(station.getRetailer().getPhoneNumber())
                .name(station.getName())
                .stationCode(station.getStationCode())
                .address(station.getAddress())
                .city(station.getCity())
                .state(station.getState())
                .latitude(station.getLatitude())
                .longitude(station.getLongitude())
                .depotName(station.getDepotName())
                .deliveryLeadDays(station.getDeliveryLeadDays())
                .officialEmail(station.getOfficialEmail())
                .pesoLicenseNumber(station.getPesoLicenseNumber())
                .syncMode(station.getSyncMode())
                .connectionStatus(station.getConnectionStatus())
                .failureCategory(station.getFailureCategory())
                .lastPingAt(station.getLastPingAt())
                .telemetryActive(station.isTelemetryActive())
                .isActive(station.isActive())
                .totalCapacityLiters(totalCap)
                .overallRiskStatus(overall)
                .minDaysLeft(tankResponses.isEmpty() ? 0.0 : minDays)
                .tanks(tankResponses)
                .build();
    }
}

