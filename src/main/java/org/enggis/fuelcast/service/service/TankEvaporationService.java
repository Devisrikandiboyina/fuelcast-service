package org.enggis.fuelcast.service.service;

import lombok.RequiredArgsConstructor;
import org.enggis.fuelcast.service.context.SecurityContextUtils;
import org.enggis.fuelcast.service.dto.request.EvaporationRequest;
import org.enggis.fuelcast.service.dto.request.VerifyEvaporationRequest;
import org.enggis.fuelcast.service.dto.response.TankEvaporationResponse;
import org.enggis.fuelcast.service.entity.FuelTankEntity;
import org.enggis.fuelcast.service.entity.FuelTestingRecordEntity;
import org.enggis.fuelcast.service.entity.MeterReadingEntity;
import org.enggis.fuelcast.service.entity.OperationalAlertEntity;
import org.enggis.fuelcast.service.entity.RefillOrderEntity;
import org.enggis.fuelcast.service.entity.StaffProfileEntity;
import org.enggis.fuelcast.service.entity.StationEntity;
import org.enggis.fuelcast.service.entity.TankEvaporationRecordEntity;
import org.enggis.fuelcast.service.entity.TankSensorReadingEntity;
import org.enggis.fuelcast.service.entity.UserEntity;
import org.enggis.fuelcast.service.enums.AlertSeverity;
import org.enggis.fuelcast.service.enums.LedgerMovementType;
import org.enggis.fuelcast.service.enums.RefillOrderStatus;
import org.enggis.fuelcast.service.exception.BusinessValidationException;
import org.enggis.fuelcast.service.exception.ResourceNotFoundException;
import org.enggis.fuelcast.service.repository.FuelTankRepository;
import org.enggis.fuelcast.service.repository.FuelTestingRecordRepository;
import org.enggis.fuelcast.service.repository.MeterReadingRepository;
import org.enggis.fuelcast.service.repository.OperationalAlertRepository;
import org.enggis.fuelcast.service.repository.RefillOrderRepository;
import org.enggis.fuelcast.service.repository.StaffProfileRepository;
import org.enggis.fuelcast.service.repository.TankEvaporationRecordRepository;
import org.enggis.fuelcast.service.repository.TankSensorReadingRepository;
import org.enggis.fuelcast.service.repository.UserRepository;
import org.enggis.fuelcast.service.service.TankReconciliationCalculator.Movements;
import org.enggis.fuelcast.service.service.TankReconciliationCalculator.Result;
import org.enggis.fuelcast.service.service.impl.RetailerScopeHelper;
import org.enggis.fuelcast.service.service.impl.StationTankServiceImpl;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/**
 * Daily stock reconciliation of each tank. The movements are worked out again on every read, so a shift that closes or
 * a reading that is corrected after the dip still counts; the saved figures are those of the last dip or verification.
 * Today's dip also sets the tank's level.
 */
@Service
@RequiredArgsConstructor
public class TankEvaporationService {

    public static final String UNVERIFIED_EVAPORATION = "UNVERIFIED_EVAPORATION";

    private final RetailerScopeHelper retailerScopeHelper;
    private final FuelTankRepository tankRepository;
    private final TankSensorReadingRepository tankReadingRepository;
    private final RefillOrderRepository orderRepository;
    private final MeterReadingRepository meterReadingRepository;
    private final FuelTestingRecordRepository testingRepository;
    private final TankEvaporationRecordRepository recordRepository;
    private final OperationalAlertRepository alertRepository;
    private final StaffProfileRepository staffProfileRepository;
    private final UserRepository userRepository;
    private final NotificationService notificationService;
    private final TankStockService tankStockService;
    private final StationTankServiceImpl stationTankService;

    private record Day(Movements movements, int openNozzles) {
    }

    @Transactional(readOnly = true)
    public List<TankEvaporationResponse> getStationSummary(UUID stationId, LocalDate date) {
        StationEntity station = retailerScopeHelper.resolveAccessibleStation(stationId, null);
        LocalDate businessDate = date != null ? date : today();
        return tankRepository.findAllByStationIdAndTenantIdAndIsDeletedFalse(station.getId(), station.getTenantId()).stream()
                .filter(FuelTankEntity::isActive)
                .map(tank -> {
                    Day day = dayOf(tank, businessDate);
                    return recordRepository.findByTankIdAndBusinessDateAndIsDeletedFalse(tank.getId(), businessDate)
                            .map(record -> toResponse(record, day))
                            .orElseGet(() -> notLogged(tank, businessDate, day));
                })
                .toList();
    }

    @Transactional
    public TankEvaporationResponse report(UUID tankId, EvaporationRequest request) {
        FuelTankEntity tank = tankRepository.findById(tankId).filter(t -> !t.isDeleted() && t.isActive())
                .orElseThrow(() -> new ResourceNotFoundException("Tank not found with id: " + tankId));
        StationEntity station = retailerScopeHelper.resolveAccessibleStation(tank.getStation().getId(), null);
        LocalDate date = request.getBusinessDate() != null ? request.getBusinessDate() : today();
        if (date.isAfter(today())) {
            throw new BusinessValidationException("The date cannot be in the future");
        }
        if (request.getPhysicalDipLiters().compareTo(tank.getCapacityLiters()) > 0) {
            throw new BusinessValidationException("The dip cannot be more than the tank capacity (" + tank.getCapacityLiters() + " L)");
        }

        UserEntity reporter = userRepository.findById(SecurityContextUtils.getUserId())
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));
        TankEvaporationRecordEntity record = recordRepository
                .findByTankIdAndBusinessDateAndIsDeletedFalse(tankId, date)
                .orElseGet(() -> TankEvaporationRecordEntity.builder()
                        .station(station).tank(tank).businessDate(date)
                        .verifiedEvaporationLiters(BigDecimal.ZERO)
                        .tenantId(tank.getTenantId()).build());
        if (record.getVerifiedAt() != null) {
            throw new BusinessValidationException("The evaporation of " + tank.getTankName() + " on " + date
                    + " is already verified");
        }
        // Saving again only to change the evaporation or remarks is not a new measurement.
        boolean newDip = record.getPhysicalDipLiters() == null
                || record.getPhysicalDipLiters().compareTo(request.getPhysicalDipLiters()) != 0;
        if (newDip) {
            record.setPhysicalDipLiters(request.getPhysicalDipLiters());
            record.setDipTakenAt(earlier(Instant.now(), startOf(date.plusDays(1))));
        }
        record.setReportedEvaporationLiters(request.getReportedEvaporationLiters());
        record.setNotes(request.getNotes());
        record.setReportedByUserId(reporter.getId());
        record.setReportedByName(StaffDutyService.fullName(reporter));
        Day day = dayOf(tank, date);
        apply(record, day.movements());
        TankEvaporationRecordEntity saved = recordRepository.saveAndFlush(record);

        if (newDip && date.equals(today())) {
            setLevel(tank, request, record.getDipTakenAt());
        }
        closeAlerts(saved.getId());
        if (saved.getPendingVerificationLiters().signum() > 0) {
            raiseAlert(saved);
        }
        return toResponse(saved, day);
    }

    @Transactional
    public TankEvaporationResponse verify(UUID recordId, VerifyEvaporationRequest request) {
        TankEvaporationRecordEntity record = recordRepository
                .findByIdForUpdate(recordId, SecurityContextUtils.getTenantId())
                .orElseThrow(() -> new ResourceNotFoundException("Evaporation record not found with id: " + recordId));
        retailerScopeHelper.resolveAccessibleStation(record.getStation().getId(), null);
        if (record.getReportedEvaporationLiters().signum() == 0) {
            throw new BusinessValidationException("No evaporation was reported for this tank");
        }
        if (isOwnStaffClaim(record)) {
            throw new BusinessValidationException("You cannot verify your own evaporation report");
        }
        if (request.getVerifiedEvaporationLiters().compareTo(record.getReportedEvaporationLiters()) > 0) {
            throw new BusinessValidationException("You cannot verify more than the "
                    + record.getReportedEvaporationLiters() + " L that was reported");
        }
        Day day = dayOf(record.getTank(), record.getBusinessDate());
        record.setVerifiedEvaporationLiters(request.getVerifiedEvaporationLiters());
        record.setVerifiedByUserId(SecurityContextUtils.getUserId());
        record.setVerifiedAt(Instant.now());
        record.setReviewNotes(request.getReviewNotes());
        deductFromStock(record);
        apply(record, day.movements());
        closeAlerts(record.getId());
        if (record.getPendingVerificationLiters().signum() > 0) {
            raiseAlert(record);
        }
        return toResponse(recordRepository.save(record), day);
    }

    /**
     * Takes verified evaporation off the tank's level, or gives some back if less is accepted later. Fuel that evaporated
     * before a measurement is already missing from it, so nothing is taken off once the level was set by this dip or a
     * later one. That leaves dips entered for an earlier date.
     */
    private void deductFromStock(TankEvaporationRecordEntity record) {
        FuelTankEntity tank = record.getTank();
        Instant dipTakenAt = record.getDipTakenAt() != null ? record.getDipTakenAt()
                : earlier(record.getCreatedAt(), startOf(record.getBusinessDate().plusDays(1)));
        if (tank.getStockMeasuredAt() != null && !tank.getStockMeasuredAt().isBefore(dipTakenAt)) {
            return;
        }
        BigDecimal deducted = record.getStockDeductedLiters() != null ? record.getStockDeductedLiters() : BigDecimal.ZERO;
        BigDecimal change = record.getVerifiedEvaporationLiters().subtract(deducted);
        if (change.signum() != 0) {
            FuelTankEntity updated = tankStockService.post(tank, LedgerMovementType.EVAPORATION_LOSS, change.negate(),
                    record.getId(), "Verified evaporation for " + record.getBusinessDate());
            record.setStockDeductedLiters(record.getVerifiedEvaporationLiters());
            stationTankService.evaluateAndCreateAlertIfNeeded(updated);
        }
    }

    private static Instant earlier(Instant a, Instant b) {
        return a.isBefore(b) ? a : b;
    }

    private Day dayOf(FuelTankEntity tank, LocalDate date) {
        BigDecimal deliveries = orderRepository
                .findAllByTankIdAndStatusAndDeliveredAtGreaterThanEqualAndDeliveredAtLessThanAndIsDeletedFalse(
                        tank.getId(), RefillOrderStatus.DELIVERED, startOf(date), startOf(date.plusDays(1))).stream()
                .map(RefillOrderEntity::getDeliveredQuantityLiters).filter(Objects::nonNull)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        List<MeterReadingEntity> readings = meterReadingRepository
                .findAllByStationIdAndBusinessDateAndTenantIdAndIsDeletedFalse(
                        tank.getStation().getId(), date, tank.getTenantId()).stream()
                .filter(r -> r.getTank().getId().equals(tank.getId())).toList();
        BigDecimal metered = readings.stream().map(MeterReadingEntity::getConsumedLiters).filter(Objects::nonNull)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal returned = testingRepository
                .findAllByStationIdAndBusinessDateBetweenAndIsDeletedFalseOrderByTestedAtDesc(
                        tank.getStation().getId(), date, date).stream()
                .filter(t -> t.getTank().getId().equals(tank.getId()))
                .map(FuelTestingRecordEntity::getReturnedToTankLiters).reduce(BigDecimal.ZERO, BigDecimal::add);
        int open = (int) readings.stream().filter(r -> r.getClosingTotalizerLiters() == null).count();
        return new Day(new Movements(closingStock(tank, date.minusDays(1)), deliveries, metered, returned), open);
    }

    /** The dip logged for that date, else the last manual dip of that date, else its last sensor reading if it has one. */
    private BigDecimal closingStock(FuelTankEntity tank, LocalDate date) {
        return recordRepository.findByTankIdAndBusinessDateAndIsDeletedFalse(tank.getId(), date)
                .map(TankEvaporationRecordEntity::getPhysicalDipLiters)
                .orElseGet(() -> {
                    List<TankSensorReadingEntity> readings = tankReadingRepository
                            .findAllByTankIdAndRecordedAtGreaterThanEqualAndRecordedAtLessThanAndIsDeletedFalseOrderByRecordedAtDesc(
                                    tank.getId(), startOf(date), startOf(date.plusDays(1)));
                    return readings.stream().filter(r -> TankDipService.MANUAL_DIP.equals(r.getSensorSource())).findFirst()
                            .or(() -> StationSettingsService.sensorEnabled(tank.getStation())
                                    ? readings.stream().findFirst() : Optional.empty())
                            .map(TankSensorReadingEntity::getMeasuredVolumeLiters).orElse(null);
                });
    }

    private static void apply(TankEvaporationRecordEntity record, Movements movements) {
        Result result = TankReconciliationCalculator.reconcile(movements, record.getPhysicalDipLiters(),
                record.getReportedEvaporationLiters(), record.getVerifiedEvaporationLiters());
        record.setYesterdayClosingLiters(movements.yesterdayClosing());
        record.setDeliveriesReceivedLiters(movements.deliveries());
        record.setMeteredSalesLiters(movements.meteredSales());
        record.setTestingReturnedLiters(movements.testingReturned());
        record.setExpectedBookStockLiters(result.expectedStock());
        record.setPhysicalVarianceLiters(result.variance());
        record.setPendingVerificationLiters(result.pending());
        record.setUnexplainedLossLiters(result.unexplained());
        record.setStatus(result.status());
    }

    private void setLevel(FuelTankEntity tank, EvaporationRequest request, Instant takenAt) {
        StaffProfileEntity staff = staffProfileRepository.findByUserIdAndTenantIdAndIsDeletedFalse(
                SecurityContextUtils.getUserId(), SecurityContextUtils.getTenantId()).orElse(null);
        tankStockService.measure(TankSensorReadingEntity.builder()
                .tank(tank)
                .sensorSource(TankDipService.MANUAL_DIP)
                .rawDipMm(request.getRawDipMm())
                .measuredVolumeLiters(request.getPhysicalDipLiters())
                .recordedByStaff(staff)
                .recordedAt(takenAt)
                .build());
        stationTankService.evaluateAndCreateAlertIfNeeded(tank);
    }

    private void raiseAlert(TankEvaporationRecordEntity record) {
        StationEntity station = record.getStation();
        String title = "Evaporation to verify: " + record.getTank().getTankName();
        String message = record.getReportedByName() + " reported " + record.getReportedEvaporationLiters() + " L for "
                + record.getBusinessDate() + ". " + record.getPendingVerificationLiters() + " L is not verified.";
        alertRepository.save(OperationalAlertEntity.builder()
                .distributor(station.getDistributor()).station(station).tank(record.getTank())
                .category(UNVERIFIED_EVAPORATION).severity(AlertSeverity.WARNING).referenceId(record.getId())
                .title(title).message(message).tenantId(station.getTenantId()).build());
        if (!SecurityContextUtils.isRetailer()) {
            notificationService.notifyOwner(station, title, message, "/dealer/dashboard");
        }
    }

    private void closeAlerts(UUID recordId) {
        alertRepository.findAllByReferenceIdAndResolvedFalseAndIsDeletedFalse(recordId).forEach(alert -> {
            alert.setResolved(true);
            alert.setResolvedAt(Instant.now());
        });
    }

    private static boolean isOwnStaffClaim(TankEvaporationRecordEntity record) {
        return SecurityContextUtils.isStaff() && SecurityContextUtils.getUserId().equals(record.getReportedByUserId());
    }

    private static TankEvaporationResponse toResponse(TankEvaporationRecordEntity r, Day day) {
        Movements m = day.movements();
        Result result = TankReconciliationCalculator.reconcile(m, r.getPhysicalDipLiters(),
                r.getReportedEvaporationLiters(), r.getVerifiedEvaporationLiters());
        return new TankEvaporationResponse(r.getId(), r.getTank().getId(), r.getTank().getTankName(),
                r.getTank().getFuelType(), r.getBusinessDate(), m.yesterdayClosing(), m.deliveries(), m.meteredSales(),
                m.testingReturned(), result.expectedStock(), r.getPhysicalDipLiters(), result.variance(),
                r.getReportedEvaporationLiters(), r.getVerifiedEvaporationLiters(), r.getStockDeductedLiters(), result.pending(),
                result.unexplained(), result.status(), day.openNozzles(), r.getReportedByName(),
                result.pending().signum() > 0 && !isOwnStaffClaim(r), r.getNotes(), r.getReviewNotes(), r.getVerifiedAt());
    }

    private static TankEvaporationResponse notLogged(FuelTankEntity tank, LocalDate date, Day day) {
        Movements m = day.movements();
        return new TankEvaporationResponse(null, tank.getId(), tank.getTankName(), tank.getFuelType(), date,
                m.yesterdayClosing(), m.deliveries(), m.meteredSales(), m.testingReturned(), m.expectedStock(),
                null, null, null, null, null, null, null, null, day.openNozzles(), null, false, null, null, null);
    }

    private static LocalDate today() {
        return LocalDate.now(StaffDutyService.STATION_ZONE);
    }

    private static Instant startOf(LocalDate date) {
        return date.atStartOfDay(StaffDutyService.STATION_ZONE).toInstant();
    }
}
