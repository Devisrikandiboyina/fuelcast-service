package org.enggis.fuelcast.service.service;

import lombok.RequiredArgsConstructor;
import org.enggis.fuelcast.service.context.SecurityContextUtils;
import org.enggis.fuelcast.service.dto.response.DutyNozzleResponse;
import org.enggis.fuelcast.service.dto.response.DutyPumpResponse;
import org.enggis.fuelcast.service.dto.response.DutyTotalsResponse;
import org.enggis.fuelcast.service.dto.response.MyDutyResponse;
import org.enggis.fuelcast.service.dto.response.NextStaffResponse;
import org.enggis.fuelcast.service.dto.response.NozzleHandoverResponse;
import org.enggis.fuelcast.service.dto.response.PaymentCollectionResponse;
import org.enggis.fuelcast.service.dto.response.StaffDutyResponse;
import org.enggis.fuelcast.service.entity.DispensingPointEntity;
import org.enggis.fuelcast.service.entity.FuelTestingRecordEntity;
import org.enggis.fuelcast.service.entity.MeterReadingEntity;
import org.enggis.fuelcast.service.entity.PumpEntity;
import org.enggis.fuelcast.service.entity.ReadingCorrectionRequestEntity;
import org.enggis.fuelcast.service.entity.ShiftAssignmentEntity;
import org.enggis.fuelcast.service.entity.ShiftConfigEntity;
import org.enggis.fuelcast.service.entity.ShiftHandoverEntity;
import org.enggis.fuelcast.service.entity.ShiftPaymentCollectionEntity;
import org.enggis.fuelcast.service.entity.StaffProfileEntity;
import org.enggis.fuelcast.service.entity.StationEntity;
import org.enggis.fuelcast.service.entity.UserEntity;
import org.enggis.fuelcast.service.enums.NozzleState;
import org.enggis.fuelcast.service.enums.ReadingType;
import org.enggis.fuelcast.service.enums.ShiftStatus;
import org.enggis.fuelcast.service.exception.BusinessValidationException;
import org.enggis.fuelcast.service.exception.ResourceNotFoundException;
import org.enggis.fuelcast.service.mapper.ReadingResponseMapper;
import org.enggis.fuelcast.service.repository.FuelTestingRecordRepository;
import org.enggis.fuelcast.service.repository.MeterReadingRepository;
import org.enggis.fuelcast.service.repository.ReadingCorrectionRequestRepository;
import org.enggis.fuelcast.service.repository.ShiftAssignmentRepository;
import org.enggis.fuelcast.service.repository.ShiftHandoverRepository;
import org.enggis.fuelcast.service.repository.ShiftPaymentCollectionRepository;
import org.enggis.fuelcast.service.repository.StaffProfileRepository;
import org.enggis.fuelcast.service.service.impl.RetailerScopeHelper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Builds duties: everything one person does in one shift on one date. The roster stores one assignment per nozzle, so a
 * duty is a group of assignments. Staff see their own; owners see the whole station.
 */
@Service
@RequiredArgsConstructor
public class StaffDutyService {

    public static final ZoneId STATION_ZONE = ZoneId.of("Asia/Kolkata");
    /** How early a shift may be opened before its scheduled start. */
    public static final Duration EARLY_START = Duration.ofHours(1);
    static final Duration HANDOVER_WINDOW = Duration.ofHours(24);

    private static final int HISTORY_DAYS = 30;
    private static final int MAX_HISTORY_DAYS = 92;

    private final RetailerScopeHelper retailerScopeHelper;
    private final StaffProfileRepository staffProfileRepository;
    private final ShiftAssignmentRepository assignmentRepository;
    private final MeterReadingRepository readingRepository;
    private final FuelTestingRecordRepository testingRepository;
    private final ReadingCorrectionRequestRepository correctionRepository;
    private final ShiftHandoverRepository handoverRepository;
    private final ShiftPaymentCollectionRepository paymentRepository;
    private final StationSettingsService stationSettingsService;
    private final ShiftHandoverService shiftHandoverService;
    private final ReadingResponseMapper readingMapper;

    @Transactional(readOnly = true)
    public MyDutyResponse getMyDuty() {
        StaffProfileEntity staff = currentStaff();
        LocalDate today = LocalDate.now(STATION_ZONE);
        // Unfinished work can be a few days old; the next shift can be tomorrow.
        List<StaffDutyResponse> duties = assemble(assignmentRepository
                .findAllByStaffProfileIdAndShiftDateBetweenAndIsDeletedFalse(staff.getId(), today.minusDays(7), today.plusDays(7)),
                true);
        return new MyDutyResponse(fullName(staff.getUser()), staff.getEmployeeCode(), staff.getStation().getName(),
                staff.isBunkManager(), pickCurrent(duties), shiftHandoverService.getAwaitingMyVerification());
    }

    @Transactional(readOnly = true)
    public List<StaffDutyResponse> getMyHistory(LocalDate from, LocalDate to, UUID shiftConfigId, ShiftStatus status) {
        LocalDate end = to != null ? to : LocalDate.now(STATION_ZONE);
        LocalDate start = from != null ? from : end.minusDays(HISTORY_DAYS);
        if (start.isBefore(end.minusDays(MAX_HISTORY_DAYS))) {
            throw new BusinessValidationException("Choose a period of at most " + MAX_HISTORY_DAYS + " days");
        }
        return assemble(assignmentRepository.findAllByStaffProfileIdAndShiftDateBetweenAndIsDeletedFalse(
                currentStaff().getId(), start, end), false).stream()
                .filter(d -> shiftConfigId == null || d.shiftConfigId().equals(shiftConfigId))
                .filter(d -> status == null || d.status() == status)
                .sorted(Comparator.comparing(StaffDutyResponse::scheduledStartAt).reversed())
                .toList();
    }

    /** Every duty of a station on one date, for the owner's handover and sales screens. */
    @Transactional(readOnly = true)
    public List<StaffDutyResponse> getStationDuties(UUID stationId, LocalDate date) {
        StationEntity station = retailerScopeHelper.resolveAccessibleStation(stationId, null);
        return assemble(assignmentRepository.findAllByStationIdAndShiftDateAndTenantIdAndIsDeletedFalse(
                station.getId(), date != null ? date : LocalDate.now(STATION_ZONE), station.getTenantId()), false);
    }

    private static StaffDutyResponse pickCurrent(List<StaffDutyResponse> duties) {
        Instant now = Instant.now();
        Comparator<StaffDutyResponse> byStart = Comparator.comparing(StaffDutyResponse::scheduledStartAt);
        Optional<StaffDutyResponse> active = duties.stream().filter(d -> d.status() == ShiftStatus.ACTIVE).min(byStart);
        Optional<StaffDutyResponse> next = duties.stream()
                .filter(d -> d.status() == ShiftStatus.SCHEDULED && d.scheduledEndAt().isAfter(now)).min(byStart);
        Optional<StaffDutyResponse> handedOver = duties.stream()
                .filter(d -> d.status() == ShiftStatus.HANDOVER_PENDING).max(byStart);
        return active
                .or(() -> next.filter(d -> !d.scheduledStartAt().minus(EARLY_START).isAfter(now)))
                .or(() -> handedOver)
                .or(() -> next)
                .orElse(null);
    }

    private List<StaffDutyResponse> assemble(List<ShiftAssignmentEntity> all, boolean withNextStaff) {
        List<ShiftAssignmentEntity> assignments = all.stream().filter(a -> a.getStatus() != ShiftStatus.CANCELLED).toList();
        if (assignments.isEmpty()) {
            return List.of();
        }
        DutyData data = load(assignments);
        record DutyKey(UUID staffId, UUID shiftId, LocalDate date) {
        }
        return assignments.stream()
                .collect(Collectors.groupingBy(a -> new DutyKey(a.getStaffProfile().getId(), a.getShiftConfig().getId(),
                        a.getShiftDate()), LinkedHashMap::new, Collectors.toList()))
                .values().stream()
                .map(duty -> toDuty(duty, data, withNextStaff))
                .sorted(Comparator.comparing(StaffDutyResponse::scheduledStartAt).thenComparing(StaffDutyResponse::staffName))
                .toList();
    }

    private record DutyData(Map<UUID, MeterReadingEntity> readings, Map<UUID, List<FuelTestingRecordEntity>> tests,
            Map<UUID, List<ReadingCorrectionRequestEntity>> corrections, Map<UUID, ShiftHandoverEntity> handovers,
            Map<UUID, ShiftPaymentCollectionEntity> payments, Map<UUID, StationSettingsService.PriceList> prices) {
    }

    private DutyData load(List<ShiftAssignmentEntity> assignments) {
        List<UUID> ids = assignments.stream().map(ShiftAssignmentEntity::getId).toList();
        Map<UUID, MeterReadingEntity> readings = readingRepository.findAllByShiftAssignmentIdInAndIsDeletedFalse(ids).stream()
                .collect(Collectors.toMap(r -> r.getShiftAssignment().getId(), Function.identity(), (a, b) -> a));
        List<UUID> readingIds = readings.values().stream().map(MeterReadingEntity::getId).toList();
        return new DutyData(readings,
                testingRepository.findAllByShiftAssignmentIdInAndIsDeletedFalseOrderByTestedAt(ids).stream()
                        .collect(Collectors.groupingBy(t -> t.getShiftAssignment().getId())),
                correctionRepository.findAllByMeterReadingIdInAndIsDeletedFalseOrderByCreatedAtDesc(readingIds).stream()
                        .collect(Collectors.groupingBy(c -> c.getMeterReading().getId())),
                handoverRepository.findAllByOutgoingShiftIdInAndIsDeletedFalse(ids).stream()
                        .collect(Collectors.toMap(h -> h.getOutgoingShift().getId(), Function.identity(), (a, b) -> a)),
                paymentRepository.findAllByShiftAssignmentIdInAndIsDeletedFalse(ids).stream()
                        .collect(Collectors.toMap(p -> p.getShiftAssignment().getId(), Function.identity())),
                assignments.stream().map(a -> a.getStation().getId()).distinct()
                        .collect(Collectors.toMap(Function.identity(), stationSettingsService::pricesOf)));
    }

    private StaffDutyResponse toDuty(List<ShiftAssignmentEntity> duty, DutyData data, boolean withNextStaff) {
        ShiftAssignmentEntity first = duty.stream().min(Comparator.comparing(ShiftAssignmentEntity::getId)).orElseThrow();
        ShiftConfigEntity shift = first.getShiftConfig();

        Map<String, List<ShiftAssignmentEntity>> byPump = duty.stream()
                .filter(a -> a.getDispensingPoint() != null)
                .sorted(Comparator.comparing(a -> a.getDispensingPoint().getPointCode()))
                .collect(Collectors.groupingBy(a -> pumpName(a.getDispensingPoint()), LinkedHashMap::new, Collectors.toList()));
        List<DutyPumpResponse> pumps = byPump.entrySet().stream().map(e -> {
            PumpEntity pump = e.getValue().getFirst().getDispensingPoint().getPump();
            return new DutyPumpResponse(pump != null ? pump.getId() : null, e.getKey(),
                    pump != null ? pump.getPumpCode() : null,
                    e.getValue().stream().map(a -> toNozzle(a, data)).toList());
        }).toList();

        ShiftPaymentCollectionEntity payment = duty.stream().map(a -> data.payments().get(a.getId()))
                .filter(Objects::nonNull).findFirst().orElse(null);
        ShiftStatus status = combinedStatus(duty);
        return new StaffDutyResponse(first.getId(), first.getStation().getId(), first.getStation().getName(),
                fullName(first.getStaffProfile().getUser()), first.getStaffProfile().getEmployeeCode(),
                shift.getId(), shift.getName(), shift.getShiftType(), shift.isOvernight(), first.getShiftDate(),
                first.getScheduledStartAt(), first.getScheduledEndAt(),
                duty.stream().map(ShiftAssignmentEntity::getActualStartAt).filter(Objects::nonNull).min(Comparator.naturalOrder()).orElse(null),
                duty.stream().map(ShiftAssignmentEntity::getActualEndAt).filter(Objects::nonNull).max(Comparator.naturalOrder()).orElse(null),
                status, pumps, totals(pumps),
                payment != null ? new PaymentCollectionResponse(payment.getCashAmount(), payment.getUpiAmount(),
                        payment.getCardAmount(), payment.getTotalCollected(), payment.getExpectedSalesAmount(),
                        payment.getPaymentDifference(), payment.getRemarks()) : null,
                withNextStaff && status == ShiftStatus.ACTIVE ? nextStaff(duty) : List.of(),
                StationSettingsService.testingLimit(first.getStation()));
    }

    private DutyNozzleResponse toNozzle(ShiftAssignmentEntity a, DutyData data) {
        DispensingPointEntity point = a.getDispensingPoint();
        MeterReadingEntity reading = data.readings().get(a.getId());
        List<FuelTestingRecordEntity> tests = data.tests().getOrDefault(a.getId(), List.of());
        BigDecimal price = data.prices().get(a.getStation().getId()).at(point.getFuelType(), a.getScheduledStartAt());
        ShiftSalesCalculator.NozzleSale sale = ShiftSalesCalculator.nozzleSale(reading, tests, price);
        List<ReadingCorrectionRequestEntity> corrections = reading != null
                ? data.corrections().getOrDefault(reading.getId(), List.of()) : List.of();
        ShiftHandoverEntity handover = data.handovers().get(a.getId());
        NozzleState state = reading == null ? NozzleState.LOCKED
                : reading.getClosingTotalizerLiters() == null ? NozzleState.OPEN : NozzleState.CLOSED;
        return new DutyNozzleResponse(a.getId(), point.getId(), point.getPointCode(), point.getName(), point.getFuelType(),
                a.getStatus(), state, price, reading == null ? point.getCurrentTotalizerLiters() : null,
                reading != null ? readingMapper.toReadingResponse(reading) : null,
                tests.stream().map(FuelTestingService::toResponse).toList(),
                sale.dispensed(), sale.testing(), sale.billable(), sale.amount(),
                reading != null ? readingMapper.toEditState(reading, ReadingType.OPENING, corrections) : null,
                reading != null ? readingMapper.toEditState(reading, ReadingType.CLOSING, corrections) : null,
                handover != null ? new NozzleHandoverResponse(handover.getId(), handover.getStatus(),
                        fullName(handover.getIncomingStaff().getUser()),
                        handover.getIncomingShift().getShiftConfig().getName(), handover.getDiscrepancyReason()) : null);
    }

    private static DutyTotalsResponse totals(List<DutyPumpResponse> pumps) {
        List<DutyNozzleResponse> nozzles = pumps.stream().flatMap(p -> p.nozzles().stream()).toList();
        return new DutyTotalsResponse(
                ShiftSalesCalculator.sumOrNull(nozzles.stream().map(DutyNozzleResponse::dispensedLiters).toList()),
                nozzles.stream().map(DutyNozzleResponse::testingLiters).reduce(BigDecimal.ZERO, BigDecimal::add),
                ShiftSalesCalculator.sumOrNull(nozzles.stream().map(DutyNozzleResponse::billableLiters).toList()),
                ShiftSalesCalculator.sumOrNull(nozzles.stream().map(DutyNozzleResponse::expectedAmount).toList()),
                nozzles.stream().filter(n -> n.pricePerLiter() == null).map(DutyNozzleResponse::fuelType).distinct().toList());
    }

    private List<NextStaffResponse> nextStaff(List<ShiftAssignmentEntity> duty) {
        return duty.stream()
                .map(a -> findNext(a).orElse(null)).filter(Objects::nonNull)
                .map(n -> new NextStaffResponse(fullName(n.getStaffProfile().getUser()), n.getStaffProfile().getEmployeeCode(),
                        n.getShiftConfig().getName(), n.getScheduledStartAt()))
                .distinct().toList();
    }

    /** Who takes over a nozzle, from the roster. Nobody can hand over to themselves. */
    Optional<ShiftAssignmentEntity> findNext(ShiftAssignmentEntity a) {
        if (a.getDispensingPoint() == null) {
            return Optional.empty();
        }
        return assignmentRepository.findUpcomingOnNozzle(a.getDispensingPoint().getId(), a.getScheduledStartAt(),
                        a.getScheduledEndAt().plus(HANDOVER_WINDOW)).stream().findFirst()
                .filter(n -> !n.getStaffProfile().getId().equals(a.getStaffProfile().getId()));
    }

    private static ShiftStatus combinedStatus(List<ShiftAssignmentEntity> duty) {
        Set<ShiftStatus> statuses = duty.stream().map(ShiftAssignmentEntity::getStatus).collect(Collectors.toSet());
        if (statuses.size() == 1) {
            return statuses.iterator().next();
        }
        return statuses.contains(ShiftStatus.ACTIVE) || statuses.contains(ShiftStatus.SCHEDULED)
                ? ShiftStatus.ACTIVE : ShiftStatus.HANDOVER_PENDING;
    }

    private StaffProfileEntity currentStaff() {
        return staffProfileRepository.findByUserIdAndTenantIdAndIsDeletedFalse(
                        SecurityContextUtils.getUserId(), SecurityContextUtils.getTenantId())
                .orElseThrow(() -> new ResourceNotFoundException("Staff profile not found for current user"));
    }

    private static String pumpName(DispensingPointEntity point) {
        String unit = point.getDispensingUnitName();
        return unit != null && !unit.isBlank() ? unit.trim() : point.getName();
    }

    public static String fullName(UserEntity u) {
        return ((u.getFirstName() != null ? u.getFirstName() : "") + " "
                + (u.getLastName() != null ? u.getLastName() : "")).trim();
    }
}
