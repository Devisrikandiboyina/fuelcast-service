package org.enggis.fuelcast.service.service;

import lombok.RequiredArgsConstructor;
import org.enggis.fuelcast.service.dto.request.FuelPriceRequest;
import org.enggis.fuelcast.service.dto.request.StationLimitsRequest;
import org.enggis.fuelcast.service.dto.response.FuelPriceResponse;
import org.enggis.fuelcast.service.dto.response.StationSettingsResponse;
import org.enggis.fuelcast.service.entity.DispensingPointEntity;
import org.enggis.fuelcast.service.entity.StationEntity;
import org.enggis.fuelcast.service.entity.StationFuelPriceEntity;
import org.enggis.fuelcast.service.enums.FuelType;
import org.enggis.fuelcast.service.repository.DispensingPointRepository;
import org.enggis.fuelcast.service.repository.StationFuelPriceRepository;
import org.enggis.fuelcast.service.repository.StationRepository;
import org.enggis.fuelcast.service.service.impl.RetailerScopeHelper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Fuel prices and the limits the owner sets for testing and tank dips. */
@Service
@RequiredArgsConstructor
public class StationSettingsService {

    private static final BigDecimal DEFAULT_TESTING_LITERS = BigDecimal.valueOf(5);
    private static final BigDecimal DEFAULT_DIP_TOLERANCE_LITERS = BigDecimal.valueOf(100);

    private final RetailerScopeHelper retailerScopeHelper;
    private final StationRepository stationRepository;
    private final StationFuelPriceRepository priceRepository;
    private final DispensingPointRepository dispensingPointRepository;

    @Transactional(readOnly = true)
    public StationSettingsResponse getSettings(UUID stationId) {
        return toResponse(retailerScopeHelper.resolveAccessibleStation(stationId, null));
    }

    @Transactional
    public StationSettingsResponse updateLimits(UUID stationId, StationLimitsRequest request) {
        StationEntity station = retailerScopeHelper.resolveAccessibleStation(stationId, null);
        station.setAuthorizedTestingLiters(request.getAuthorizedTestingLiters());
        station.setDipVarianceToleranceLiters(request.getDipVarianceToleranceLiters());
        if (request.getSensorEnabled() != null) {
            station.setSensorEnabled(request.getSensorEnabled());
        }
        return toResponse(stationRepository.save(station));
    }

    /** Prices are never edited: a new one takes over from its effective time and past shifts keep theirs. */
    @Transactional
    public StationSettingsResponse setPrice(UUID stationId, FuelPriceRequest request) {
        StationEntity station = retailerScopeHelper.resolveAccessibleStation(stationId, null);
        priceRepository.save(StationFuelPriceEntity.builder()
                .station(station)
                .fuelType(request.getFuelType())
                .pricePerLiter(request.getPricePerLiter())
                .effectiveFrom(request.getEffectiveFrom() != null ? request.getEffectiveFrom() : Instant.now())
                .tenantId(station.getTenantId())
                .build());
        return toResponse(station);
    }

    @Transactional(readOnly = true)
    public PriceList pricesOf(UUID stationId) {
        return new PriceList(priceRepository.findAllByStationIdAndIsDeletedFalseOrderByEffectiveFromDesc(stationId));
    }

    public static BigDecimal testingLimit(StationEntity station) {
        return station.getAuthorizedTestingLiters() != null ? station.getAuthorizedTestingLiters() : DEFAULT_TESTING_LITERS;
    }

    public static boolean sensorEnabled(StationEntity station) {
        return Boolean.TRUE.equals(station.getSensorEnabled());
    }

    public static BigDecimal dipTolerance(StationEntity station) {
        return station.getDipVarianceToleranceLiters() != null
                ? station.getDipVarianceToleranceLiters() : DEFAULT_DIP_TOLERANCE_LITERS;
    }

    private StationSettingsResponse toResponse(StationEntity station) {
        PriceList prices = pricesOf(station.getId());
        List<FuelType> fuelTypes = dispensingPointRepository
                .findAllByStationIdAndTenantIdAndIsDeletedFalse(station.getId(), station.getTenantId()).stream()
                .map(DispensingPointEntity::getFuelType).distinct().sorted().toList();
        return new StationSettingsResponse(station.getId(), prices.current(Instant.now()), fuelTypes,
                testingLimit(station), dipTolerance(station), sensorEnabled(station));
    }

    /** A station's price history, newest first. */
    public record PriceList(List<StationFuelPriceEntity> newestFirst) {

        /**
         * A shift is sold at the price in force when it started. If the owner had not set any price by then, the first
         * price ever set applies, so early shifts still get a sales amount.
         */
        public BigDecimal at(FuelType fuelType, Instant time) {
            StationFuelPriceEntity first = null;
            for (StationFuelPriceEntity price : newestFirst) {
                if (price.getFuelType() != fuelType) {
                    continue;
                }
                if (!price.getEffectiveFrom().isAfter(time)) {
                    return price.getPricePerLiter();
                }
                first = price;
            }
            return first != null ? first.getPricePerLiter() : null;
        }

        private List<FuelPriceResponse> current(Instant now) {
            Map<FuelType, FuelPriceResponse> result = new EnumMap<>(FuelType.class);
            newestFirst.stream().filter(p -> !p.getEffectiveFrom().isAfter(now))
                    .forEach(p -> result.putIfAbsent(p.getFuelType(),
                            new FuelPriceResponse(p.getFuelType(), p.getPricePerLiter(), p.getEffectiveFrom())));
            return List.copyOf(result.values());
        }
    }
}
