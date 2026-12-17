package org.enggis.fuelcast.service.service.impl;

import java.util.function.Function;
import java.util.stream.Collectors;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.enggis.fuelcast.service.dto.response.DailySalesSummaryResponse;
import org.enggis.fuelcast.service.entity.*;
import org.enggis.fuelcast.service.enums.FuelType;
import org.enggis.fuelcast.service.enums.HandoverStatus;
import org.enggis.fuelcast.service.enums.ShiftStatus;
import org.enggis.fuelcast.service.exception.BusinessValidationException;
import org.enggis.fuelcast.service.repository.*;
import org.enggis.fuelcast.service.service.DailySalesService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.*;

@Service
@RequiredArgsConstructor
public class DailySalesServiceImpl implements DailySalesService {

    private final RetailerScopeHelper retailerScopeHelper;
    private final ShiftConfigRepository shiftConfigRepository;
    private final ShiftAssignmentRepository shiftAssignmentRepository;
    private final ShiftPaymentCollectionRepository paymentRepository;
    private final FuelTestingRecordRepository testingRepository;
    private final MeterReadingRepository meterReadingRepository;
    private final DailySalesSummaryRepository dailySalesSummaryRepository;
    private final ShiftHandoverRepository shiftHandoverRepository;
    private final ObjectMapper objectMapper;

    @Override
    @Transactional
    public void evaluateAndFinalizeIfAllShiftsCompleted(UUID stationId, LocalDate businessDate) {
        StationEntity station = retailerScopeHelper.resolveAccessibleStation(stationId, null);
        String tenantId = station.getTenantId();

        List<ShiftConfigEntity> configuredShifts = shiftConfigRepository
                .findAllByStationIdAndTenantIdAndIsDeletedFalseOrderByStartTimeAsc(station.getId(), tenantId)
                .stream().filter(ShiftConfigEntity::isActive).toList();

        if (configuredShifts.isEmpty()) {
            return;
        }

        List<ShiftAssignmentEntity> assignments = shiftAssignmentRepository
                .findAllByStationIdAndShiftDateAndTenantIdAndIsDeletedFalse(station.getId(), businessDate, tenantId);

        Set<UUID> completedConfigIds = completedShiftConfigIds(assignments);

        boolean allCompleted = configuredShifts.stream().allMatch(cfg -> completedConfigIds.contains(cfg.getId()));
        long unresolvedDiscrepancies = countUnresolvedDiscrepancies(station.getId(), businessDate, tenantId);
        if (allCompleted) {
            String targetStatus = unresolvedDiscrepancies == 0 ? "FINALIZED" : "PROVISIONAL";
            computeAndSave(station, businessDate, configuredShifts.size(), completedConfigIds.size(), targetStatus);
        } else if (unresolvedDiscrepancies > 0) {
            dailySalesSummaryRepository
                    .findByStationIdAndBusinessDateAndTenantIdAndIsDeletedFalse(station.getId(), businessDate, tenantId)
                    .filter(existing -> "FINALIZED".equals(existing.getStatus()))
                    .ifPresent(existing -> computeAndSave(
                            station, businessDate, configuredShifts.size(), completedConfigIds.size(), "PROVISIONAL"));
        }
    }

    @Override
    @Transactional
    public void recalculateIfPresent(UUID stationId, LocalDate businessDate) {
        if (businessDate == null) {
            return;
        }
        StationEntity station = retailerScopeHelper.resolveAccessibleStation(stationId, null);
        String tenantId = station.getTenantId();
        dailySalesSummaryRepository
                .findByStationIdAndBusinessDateAndTenantIdAndIsDeletedFalse(station.getId(), businessDate, tenantId)
                .ifPresent(existing -> {
                    int totalCfg = (int) shiftConfigRepository
                            .findAllByStationIdAndTenantIdAndIsDeletedFalseOrderByStartTimeAsc(station.getId(),
                                    tenantId)
                            .stream().filter(ShiftConfigEntity::isActive).count();
                    long completed = completedShiftConfigIds(shiftAssignmentRepository
                            .findAllByStationIdAndShiftDateAndTenantIdAndIsDeletedFalse(station.getId(), businessDate,
                                    tenantId)).size();
                    long unresolvedDiscrepancies = countUnresolvedDiscrepancies(station.getId(), businessDate, tenantId);
                    String targetStatus = unresolvedDiscrepancies > 0 ? "PROVISIONAL" : existing.getStatus();
                    computeAndSave(station, businessDate, totalCfg, (int) completed, targetStatus);
                });
    }

    @Override
    @Transactional
    public DailySalesSummaryResponse recalculateDailySales(UUID stationId, LocalDate businessDate) {
        StationEntity station = retailerScopeHelper.resolveAccessibleStation(stationId, null);
        LocalDate targetDate = businessDate != null ? businessDate : LocalDate.now();
        String tenantId = station.getTenantId();

        List<ShiftConfigEntity> configuredShifts = shiftConfigRepository
                .findAllByStationIdAndTenantIdAndIsDeletedFalseOrderByStartTimeAsc(station.getId(), tenantId)
                .stream().filter(ShiftConfigEntity::isActive).toList();
        long completed = completedShiftConfigIds(shiftAssignmentRepository
                .findAllByStationIdAndShiftDateAndTenantIdAndIsDeletedFalse(station.getId(), targetDate, tenantId)).size();

        long unresolvedDiscrepancies = countUnresolvedDiscrepancies(station.getId(), targetDate, tenantId);
        String status = (!configuredShifts.isEmpty() && completed >= configuredShifts.size()
                && unresolvedDiscrepancies == 0)
                        ? "FINALIZED"
                        : "PROVISIONAL";
        DailySalesSummaryEntity saved = computeAndSave(station, targetDate, configuredShifts.size(), (int) completed,
                status);
        return toResponse(saved, unresolvedDiscrepancies);
    }

    @Override
    @Transactional
    public DailySalesSummaryResponse finalizeDailySales(UUID stationId, LocalDate businessDate) {
        StationEntity station = retailerScopeHelper.resolveAccessibleStation(stationId, null);
        LocalDate targetDate = businessDate != null ? businessDate : LocalDate.now();
        String tenantId = station.getTenantId();

        long unresolvedDiscrepancies = countUnresolvedDiscrepancies(station.getId(), targetDate, tenantId);
        if (unresolvedDiscrepancies > 0) {
            throw new BusinessValidationException(
                    "Cannot finalize daily sales for " + targetDate + ": " + unresolvedDiscrepancies
                            + " unresolved shift handover discrepancy(ies) must be addressed first");
        }

        List<ShiftConfigEntity> configuredShifts = shiftConfigRepository
                .findAllByStationIdAndTenantIdAndIsDeletedFalseOrderByStartTimeAsc(station.getId(), tenantId)
                .stream().filter(ShiftConfigEntity::isActive).toList();
        long completed = completedShiftConfigIds(shiftAssignmentRepository
                .findAllByStationIdAndShiftDateAndTenantIdAndIsDeletedFalse(station.getId(), targetDate, tenantId)).size();

        if (!configuredShifts.isEmpty() && completed < configuredShifts.size()) {
            throw new BusinessValidationException(
                    "Cannot finalize daily sales for " + targetDate + ": only " + completed + " of "
                            + configuredShifts.size() + " configured shifts are completed");
        }

        DailySalesSummaryEntity saved = computeAndSave(
                station, targetDate, configuredShifts.size(), (int) completed, "FINALIZED");
        return toResponse(saved, 0);
    }

    @Override
    @Transactional(readOnly = true)
    public DailySalesSummaryResponse getDailySales(UUID stationId, LocalDate businessDate) {
        StationEntity station = retailerScopeHelper.resolveAccessibleStation(stationId, null);
        LocalDate targetDate = businessDate != null ? businessDate : LocalDate.now();
        String tenantId = station.getTenantId();
        long unresolvedDiscrepancies = countUnresolvedDiscrepancies(station.getId(), targetDate, tenantId);

        var existing = dailySalesSummaryRepository
                .findByStationIdAndBusinessDateAndTenantIdAndIsDeletedFalse(station.getId(), targetDate, tenantId);
        if (existing.isPresent()) {
            return toResponse(existing.get(), unresolvedDiscrepancies);
        }

        int totalCfg = (int) shiftConfigRepository
                .findAllByStationIdAndTenantIdAndIsDeletedFalseOrderByStartTimeAsc(station.getId(), tenantId)
                .stream().filter(ShiftConfigEntity::isActive).count();
        long completed = completedShiftConfigIds(shiftAssignmentRepository
                .findAllByStationIdAndShiftDateAndTenantIdAndIsDeletedFalse(station.getId(), targetDate, tenantId)).size();

        AggregationResult agg = aggregateReadings(station.getId(), targetDate, tenantId);
        return DailySalesSummaryResponse.builder()
                .stationId(station.getId())
                .stationName(station.getName())
                .businessDate(targetDate)
                .totalSalesLiters(agg.totalSales())
                .totalShiftsConfigured(totalCfg)
                .completedShiftsCount((int) completed)
                .status("PROVISIONAL")
                .finalizationBlocked(unresolvedDiscrepancies > 0)
                .unresolvedDiscrepancyCount(unresolvedDiscrepancies)
                .finalizationBlockReason(buildBlockReason(unresolvedDiscrepancies))
                .collections(collections(station.getId(), targetDate, tenantId))
                .nozzleWiseSales(agg.nozzleWise())
                .shiftWiseSales(agg.shiftWise())
                .fuelTypeWiseSales(agg.fuelTypeWise())
                .calculatedAt(Instant.now())
                .build();
    }

    @Override
    @Transactional(readOnly = true)
    public List<DailySalesSummaryResponse> getDailySalesHistory(UUID stationId, LocalDate startDate,
            LocalDate endDate) {
        StationEntity station = retailerScopeHelper.resolveAccessibleStation(stationId, null);
        LocalDate start = startDate != null ? startDate : LocalDate.now().minusDays(30);
        LocalDate end = endDate != null ? endDate : LocalDate.now();
        String tenantId = station.getTenantId();
        return dailySalesSummaryRepository
                .findAllByStationIdAndBusinessDateBetweenAndTenantIdAndIsDeletedFalseOrderByBusinessDateDesc(
                        station.getId(), start, end, tenantId)
                .stream()
                .map(e -> toResponse(e, countUnresolvedDiscrepancies(station.getId(), e.getBusinessDate(), tenantId)))
                .toList();
    }

    private DailySalesSummaryEntity computeAndSave(
            StationEntity station, LocalDate businessDate, int totalShifts, int completedShifts, String status) {
        String tenantId = station.getTenantId();
        AggregationResult agg = aggregateReadings(station.getId(), businessDate, tenantId);

        DailySalesSummaryEntity summary = dailySalesSummaryRepository
                .findByStationIdAndBusinessDateAndTenantIdAndIsDeletedFalse(station.getId(), businessDate, tenantId)
                .orElseGet(() -> DailySalesSummaryEntity.builder()
                        .station(station)
                        .businessDate(businessDate)
                        .calculatedAt(Instant.now())
                        .tenantId(tenantId)
                        .build());

        summary.setTotalSalesLiters(agg.totalSales());
        summary.setTotalShiftsConfigured(totalShifts);
        summary.setCompletedShiftsCount(completedShifts);
        summary.setStatus(status);
        summary.setNozzleWiseJson(toJson(agg.nozzleWise()));
        summary.setShiftWiseJson(toJson(agg.shiftWise()));
        summary.setFuelTypeWiseJson(toJson(agg.fuelTypeWise()));
        summary.setLastRecalculatedAt(Instant.now());

        return dailySalesSummaryRepository.save(summary);
    }

    private AggregationResult aggregateReadings(UUID stationId, LocalDate businessDate, String tenantId) {
        List<MeterReadingEntity> readings = meterReadingRepository
                .findAllByStationIdAndBusinessDateAndTenantIdAndIsDeletedFalse(stationId, businessDate, tenantId);

        Map<UUID, BigDecimal> returned = testingRepository
                .findAllByStationIdAndBusinessDateBetweenAndIsDeletedFalseOrderByTestedAtDesc(
                        stationId, businessDate, businessDate).stream()
                .collect(Collectors.toMap(t -> t.getShiftAssignment().getId(),
                        FuelTestingRecordEntity::getReturnedToTankLiters, BigDecimal::add));

        BigDecimal total = BigDecimal.ZERO;
        Map<UUID, DailySalesSummaryResponse.NozzleSalesItem> nozzleMap = new LinkedHashMap<>();
        Map<UUID, DailySalesSummaryResponse.ShiftSalesItem> shiftMap = new LinkedHashMap<>();
        Map<FuelType, BigDecimal> fuelMap = new EnumMap<>(FuelType.class);

        for (MeterReadingEntity r : readings) {
            if (r.getConsumedLiters() == null) {
                continue;
            }
            // Testing fuel that went back to the tank passed the meter but was not sold.
            BigDecimal liters = r.getConsumedLiters()
                    .subtract(returned.getOrDefault(r.getShiftAssignment().getId(), BigDecimal.ZERO))
                    .max(BigDecimal.ZERO);
            total = total.add(liters);

            DispensingPointEntity pt = r.getDispensingPoint();
            nozzleMap.compute(pt.getId(), (id, existing) -> {
                if (existing == null) {
                    return new DailySalesSummaryResponse.NozzleSalesItem(
                            pt.getId(), pt.getPointCode(), pt.getName(), pt.getFuelType(), liters);
                }
                existing.setLitersSold(existing.getLitersSold().add(liters));
                return existing;
            });

            ShiftConfigEntity sc = r.getShiftAssignment().getShiftConfig();
            shiftMap.compute(sc.getId(), (id, existing) -> {
                if (existing == null) {
                    return new DailySalesSummaryResponse.ShiftSalesItem(sc.getId(), sc.getName(), liters);
                }
                existing.setLitersSold(existing.getLitersSold().add(liters));
                return existing;
            });

            fuelMap.merge(pt.getFuelType(), liters, BigDecimal::add);
        }

        List<DailySalesSummaryResponse.FuelTypeSalesItem> fuelList = fuelMap.entrySet().stream()
                .map(e -> new DailySalesSummaryResponse.FuelTypeSalesItem(e.getKey(), e.getValue()))
                .toList();

        return new AggregationResult(
                total,
                new ArrayList<>(nozzleMap.values()),
                new ArrayList<>(shiftMap.values()),
                fuelList);
    }

    private record AggregationResult(
            BigDecimal totalSales,
            List<DailySalesSummaryResponse.NozzleSalesItem> nozzleWise,
            List<DailySalesSummaryResponse.ShiftSalesItem> shiftWise,
            List<DailySalesSummaryResponse.FuelTypeSalesItem> fuelTypeWise) {
    }

    private String toJson(Object value) {
        try {
            return objectMapper.writeValueAsString(value);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("Failed serializing daily sales breakdown", e);
        }
    }

    private <T> List<T> fromJson(String json, TypeReference<List<T>> typeRef) {
        if (json == null || json.isBlank()) {
            return List.of();
        }
        try {
            return objectMapper.readValue(json, typeRef);
        } catch (JsonProcessingException e) {
            return List.of();
        }
    }

    private long countUnresolvedDiscrepancies(UUID stationId, LocalDate businessDate, String tenantId) {
        if (businessDate == null) {
            return 0;
        }
        return shiftHandoverRepository
                .findAllByStationAndStatusAffectingDate(stationId, HandoverStatus.DISCREPANCY, businessDate, tenantId)
                .size();
    }

    private DailySalesSummaryResponse.Collections collections(UUID stationId, LocalDate date, String tenantId) {
        List<ShiftPaymentCollectionEntity> payments = paymentRepository
                .findAllByStationIdAndBusinessDateAndIsDeletedFalse(stationId, date);
        Function<Function<ShiftPaymentCollectionEntity, BigDecimal>, BigDecimal> sum = field -> payments.stream()
                .map(field).filter(Objects::nonNull).reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal testing = testingRepository
                .findAllByStationIdAndBusinessDateBetweenAndIsDeletedFalseOrderByTestedAtDesc(stationId, date, date).stream()
                .map(FuelTestingRecordEntity::getReturnedToTankLiters).reduce(BigDecimal.ZERO, BigDecimal::add);
        long handoversPending = shiftAssignmentRepository
                .findAllByStationIdAndShiftDateAndTenantIdAndIsDeletedFalse(stationId, date, tenantId).stream()
                .filter(a -> a.getStatus() == ShiftStatus.HANDOVER_PENDING).count();
        return new DailySalesSummaryResponse.Collections(
                sum.apply(ShiftPaymentCollectionEntity::getCashAmount),
                sum.apply(ShiftPaymentCollectionEntity::getUpiAmount),
                sum.apply(ShiftPaymentCollectionEntity::getCardAmount),
                sum.apply(ShiftPaymentCollectionEntity::getTotalCollected),
                sum.apply(ShiftPaymentCollectionEntity::getExpectedSalesAmount),
                sum.apply(ShiftPaymentCollectionEntity::getPaymentDifference),
                payments.stream().anyMatch(p -> p.getExpectedSalesAmount() == null),
                testing, handoversPending);
    }

    private String buildBlockReason(long unresolvedDiscrepancies) {
        if (unresolvedDiscrepancies <= 0) {
            return null;
        }
        return unresolvedDiscrepancies
                + " unresolved shift handover discrepancy(ies) must be addressed before finalization";
    }

    private DailySalesSummaryResponse toResponse(DailySalesSummaryEntity e, long unresolvedDiscrepancies) {
        String effectiveStatus = unresolvedDiscrepancies > 0 ? "PROVISIONAL" : e.getStatus();
        return DailySalesSummaryResponse.builder()
                .id(e.getId())
                .stationId(e.getStation().getId())
                .stationName(e.getStation().getName())
                .businessDate(e.getBusinessDate())
                .totalSalesLiters(e.getTotalSalesLiters())
                .totalShiftsConfigured(e.getTotalShiftsConfigured())
                .completedShiftsCount(e.getCompletedShiftsCount())
                .status(effectiveStatus)
                .finalizationBlocked(unresolvedDiscrepancies > 0)
                .unresolvedDiscrepancyCount(unresolvedDiscrepancies)
                .finalizationBlockReason(buildBlockReason(unresolvedDiscrepancies))
                .collections(collections(e.getStation().getId(), e.getBusinessDate(), e.getTenantId()))
                .nozzleWiseSales(fromJson(e.getNozzleWiseJson(), new TypeReference<>() {
                }))
                .shiftWiseSales(fromJson(e.getShiftWiseJson(), new TypeReference<>() {
                }))
                .fuelTypeWiseSales(fromJson(e.getFuelTypeWiseJson(), new TypeReference<>() {
                }))
                .calculatedAt(e.getCalculatedAt())
                .lastRecalculatedAt(e.getLastRecalculatedAt())
                .build();
    }

    /** A shift is complete only when every non-cancelled assignment in it is completed. */
    private static Set<UUID> completedShiftConfigIds(List<ShiftAssignmentEntity> assignments) {
        Set<UUID> completed = new HashSet<>();
        Set<UUID> open = new HashSet<>();
        for (ShiftAssignmentEntity a : assignments) {
            if (a.getStatus() == ShiftStatus.COMPLETED) {
                completed.add(a.getShiftConfig().getId());
            } else if (a.getStatus() != ShiftStatus.CANCELLED) {
                open.add(a.getShiftConfig().getId());
            }
        }
        completed.removeAll(open);
        return completed;
    }
}
