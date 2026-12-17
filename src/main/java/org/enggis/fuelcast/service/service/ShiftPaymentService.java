package org.enggis.fuelcast.service.service;

import lombok.RequiredArgsConstructor;
import org.enggis.fuelcast.service.dto.request.PaymentCollectionRequest;
import org.enggis.fuelcast.service.entity.FuelTestingRecordEntity;
import org.enggis.fuelcast.service.entity.MeterReadingEntity;
import org.enggis.fuelcast.service.entity.ShiftAssignmentEntity;
import org.enggis.fuelcast.service.entity.ShiftPaymentCollectionEntity;
import org.enggis.fuelcast.service.repository.FuelTestingRecordRepository;
import org.enggis.fuelcast.service.repository.MeterReadingRepository;
import org.enggis.fuelcast.service.repository.ShiftAssignmentRepository;
import org.enggis.fuelcast.service.repository.ShiftPaymentCollectionRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Collectors;

/** The money side of a duty: what was collected against what the meters say was sold. */
@Service
@RequiredArgsConstructor
public class ShiftPaymentService {

    private final ShiftAssignmentRepository assignmentRepository;
    private final MeterReadingRepository readingRepository;
    private final FuelTestingRecordRepository testingRepository;
    private final ShiftPaymentCollectionRepository paymentRepository;
    private final StationSettingsService stationSettingsService;

    /** Saves the collection for the whole duty, replacing an earlier entry. */
    @Transactional
    public ShiftPaymentCollectionEntity save(List<ShiftAssignmentEntity> duty, PaymentCollectionRequest request) {
        ShiftAssignmentEntity anchor = anchor(duty);
        ShiftPaymentCollectionEntity payment = find(duty).orElseGet(() -> ShiftPaymentCollectionEntity.builder()
                .station(anchor.getStation()).shiftAssignment(anchor).businessDate(anchor.getShiftDate())
                .tenantId(anchor.getTenantId()).build());
        payment.setCashAmount(request.getCashAmount());
        payment.setUpiAmount(request.getUpiAmount());
        payment.setCardAmount(request.getCardAmount());
        payment.setTotalCollected(request.getCashAmount().add(request.getUpiAmount()).add(request.getCardAmount()));
        payment.setRemarks(request.getRemarks());
        applyExpected(payment, duty);
        return paymentRepository.save(payment);
    }

    /** Refreshes the expected amount after a corrected reading or a reviewed fuel test. */
    @Transactional
    public void recalculate(ShiftAssignmentEntity assignment) {
        List<ShiftAssignmentEntity> duty = dutyOf(assignment);
        find(duty).ifPresent(payment -> {
            applyExpected(payment, duty);
            paymentRepository.save(payment);
        });
    }

    /** Fills in amounts that were unknown because the owner had not set a price yet. */
    @Transactional
    public void fillMissingAmounts(UUID stationId) {
        paymentRepository.findAllByStationIdAndExpectedSalesAmountIsNullAndIsDeletedFalse(stationId)
                .forEach(payment -> recalculate(payment.getShiftAssignment()));
    }

    public List<ShiftAssignmentEntity> dutyOf(ShiftAssignmentEntity a) {
        return assignmentRepository.findDuty(a.getStaffProfile().getId(), a.getShiftConfig().getId(), a.getShiftDate(),
                a.getStation().getId());
    }

    private Optional<ShiftPaymentCollectionEntity> find(List<ShiftAssignmentEntity> duty) {
        return paymentRepository.findAllByShiftAssignmentIdInAndIsDeletedFalse(
                duty.stream().map(ShiftAssignmentEntity::getId).toList()).stream().findFirst();
    }

    private void applyExpected(ShiftPaymentCollectionEntity payment, List<ShiftAssignmentEntity> duty) {
        List<UUID> ids = duty.stream().map(ShiftAssignmentEntity::getId).toList();
        Map<UUID, List<FuelTestingRecordEntity>> tests = testingRepository
                .findAllByShiftAssignmentIdInAndIsDeletedFalseOrderByTestedAt(ids).stream()
                .collect(Collectors.groupingBy(t -> t.getShiftAssignment().getId()));
        StationSettingsService.PriceList prices = stationSettingsService.pricesOf(payment.getStation().getId());
        List<BigDecimal> amounts = new ArrayList<>();
        for (MeterReadingEntity r : readingRepository.findAllByShiftAssignmentIdInAndIsDeletedFalse(ids)) {
            BigDecimal price = prices.at(r.getDispensingPoint().getFuelType(), r.getShiftAssignment().getScheduledStartAt());
            amounts.add(ShiftSalesCalculator.nozzleSale(r,
                    tests.getOrDefault(r.getShiftAssignment().getId(), List.of()), price).amount());
        }
        BigDecimal expected = ShiftSalesCalculator.sumOrNull(amounts);
        payment.setExpectedSalesAmount(expected);
        payment.setPaymentDifference(expected != null ? payment.getTotalCollected().subtract(expected) : null);
    }

    private static ShiftAssignmentEntity anchor(List<ShiftAssignmentEntity> duty) {
        return duty.stream().min(Comparator.comparing(ShiftAssignmentEntity::getId)).orElseThrow();
    }
}
