package org.enggis.fuelcast.service.service;

import lombok.RequiredArgsConstructor;
import org.enggis.fuelcast.service.context.SecurityContextUtils;
import org.enggis.fuelcast.service.dto.request.ManualDipRequest;
import org.enggis.fuelcast.service.dto.response.DipComparisonResponse;
import org.enggis.fuelcast.service.dto.response.DipTankResponse;
import org.enggis.fuelcast.service.dto.response.TankDipResponse;
import org.enggis.fuelcast.service.entity.FuelTankEntity;
import org.enggis.fuelcast.service.entity.OperationalAlertEntity;
import org.enggis.fuelcast.service.entity.StaffProfileEntity;
import org.enggis.fuelcast.service.entity.StationEntity;
import org.enggis.fuelcast.service.entity.TankSensorReadingEntity;
import org.enggis.fuelcast.service.enums.AlertSeverity;
import org.enggis.fuelcast.service.exception.BusinessValidationException;
import org.enggis.fuelcast.service.exception.ResourceNotFoundException;
import org.enggis.fuelcast.service.repository.FuelTankRepository;
import org.enggis.fuelcast.service.repository.OperationalAlertRepository;
import org.enggis.fuelcast.service.repository.StaffProfileRepository;
import org.enggis.fuelcast.service.repository.TankSensorReadingRepository;
import org.enggis.fuelcast.service.service.impl.RetailerScopeHelper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

/** Physical dips are kept apart from book stock: they are compared with it, never written over it. */
@Service
@RequiredArgsConstructor
public class TankDipService {

    public static final String MANUAL_DIP = "MANUAL_DIP";

    private final RetailerScopeHelper retailerScopeHelper;
    private final StaffProfileRepository staffProfileRepository;
    private final FuelTankRepository tankRepository;
    private final TankSensorReadingRepository readingRepository;
    private final OperationalAlertRepository alertRepository;
    private final NotificationService notificationService;

    @Transactional
    public TankDipResponse recordDip(ManualDipRequest request) {
        StaffProfileEntity staff = currentStaff();
        FuelTankEntity tank = stationTanks(staff.getStation()).stream()
                .filter(t -> t.getId().equals(request.getTankId())).findFirst()
                .orElseThrow(() -> new ResourceNotFoundException("Tank not found at your station"));
        if (request.getMeasuredVolumeLiters().compareTo(tank.getCapacityLiters()) > 0) {
            throw new BusinessValidationException("The volume cannot be more than the tank capacity (" + tank.getCapacityLiters() + " L)");
        }
        TankSensorReadingEntity sensor = readingRepository
                .findFirstByTankIdAndSensorSourceNotAndIsDeletedFalseOrderByRecordedAtDesc(tank.getId(), MANUAL_DIP)
                .orElse(null);
        TankSensorReadingEntity dip = readingRepository.save(TankSensorReadingEntity.builder()
                .station(tank.getStation())
                .tank(tank)
                .probeCode(tank.getProbeCode())
                .sensorSource(MANUAL_DIP)
                .rawDipMm(request.getRawDipMm())
                .measuredVolumeLiters(request.getMeasuredVolumeLiters())
                .ullageLiters(tank.getCapacityLiters().subtract(request.getMeasuredVolumeLiters()))
                .recordedByStaff(staff)
                .recordedAt(Instant.now())
                .tenantId(tank.getTenantId())
                .build());
        if (sensor != null) {
            alertOnVariance(tank, dip, sensor);
        }
        return toResponse(dip);
    }

    @Transactional(readOnly = true)
    public List<DipTankResponse> getMyStationTanks() {
        return stationTanks(currentStaff().getStation()).stream()
                .map(t -> new DipTankResponse(t.getId(), t.getTankName(), t.getFuelType(), t.getCapacityLiters()))
                .toList();
    }

    @Transactional(readOnly = true)
    public List<TankDipResponse> getMyDips() {
        return readingRepository.findTop30ByRecordedByStaffIdAndIsDeletedFalseOrderByRecordedAtDesc(currentStaff().getId())
                .stream().map(TankDipService::toResponse).toList();
    }

    @Transactional(readOnly = true)
    public List<DipComparisonResponse> compare(UUID stationId) {
        StationEntity station = retailerScopeHelper.resolveAccessibleStation(stationId, null);
        BigDecimal tolerance = StationSettingsService.dipTolerance(station);
        return stationTanks(station).stream().map(tank -> {
            TankSensorReadingEntity dip = readingRepository
                    .findFirstByTankIdAndSensorSourceAndIsDeletedFalseOrderByRecordedAtDesc(tank.getId(), MANUAL_DIP)
                    .orElse(null);
            TankSensorReadingEntity sensor = readingRepository
                    .findFirstByTankIdAndSensorSourceNotAndIsDeletedFalseOrderByRecordedAtDesc(tank.getId(), MANUAL_DIP)
                    .orElse(null);
            BigDecimal variance = dip != null && sensor != null
                    ? dip.getMeasuredVolumeLiters().subtract(sensor.getMeasuredVolumeLiters()) : null;
            return new DipComparisonResponse(tank.getId(), tank.getTankName(), tank.getFuelType(),
                    tank.getCurrentVolumeLiters(), dip != null ? dip.getRawDipMm() : null,
                    dip != null ? dip.getMeasuredVolumeLiters() : null,
                    dip != null ? StaffDutyService.fullName(dip.getRecordedByStaff().getUser()) : null,
                    dip != null ? dip.getRecordedAt() : null,
                    sensor != null ? sensor.getMeasuredVolumeLiters() : null,
                    sensor != null ? sensor.getRecordedAt() : null,
                    variance, tolerance, variance != null && variance.abs().compareTo(tolerance) > 0);
        }).toList();
    }

    private void alertOnVariance(FuelTankEntity tank, TankSensorReadingEntity dip, TankSensorReadingEntity sensor) {
        StationEntity station = tank.getStation();
        BigDecimal tolerance = StationSettingsService.dipTolerance(station);
        BigDecimal variance = dip.getMeasuredVolumeLiters().subtract(sensor.getMeasuredVolumeLiters());
        if (variance.abs().compareTo(tolerance) <= 0) {
            return;
        }
        String message = tank.getTankName() + ": manual dip " + dip.getMeasuredVolumeLiters() + " L, sensor "
                + sensor.getMeasuredVolumeLiters() + " L. The difference of " + variance.abs()
                + " L is above the " + tolerance + " L tolerance.";
        alertRepository.save(OperationalAlertEntity.builder()
                .distributor(station.getDistributor()).station(station).tank(tank)
                .category("DIP_VARIANCE").severity(AlertSeverity.WARNING)
                .title("Dip and sensor differ: " + tank.getTankName()).message(message)
                .tenantId(station.getTenantId()).build());
        notificationService.notifyOwner(station, "Dip and sensor differ", message, "/dealer/dashboard");
    }

    private List<FuelTankEntity> stationTanks(StationEntity station) {
        return tankRepository.findAllByStationIdAndTenantIdAndIsDeletedFalse(station.getId(), station.getTenantId())
                .stream().filter(FuelTankEntity::isActive).toList();
    }

    private StaffProfileEntity currentStaff() {
        return staffProfileRepository.findByUserIdAndTenantIdAndIsDeletedFalse(
                        SecurityContextUtils.getUserId(), SecurityContextUtils.getTenantId())
                .orElseThrow(() -> new ResourceNotFoundException("Staff profile not found for current user"));
    }

    private static TankDipResponse toResponse(TankSensorReadingEntity r) {
        return new TankDipResponse(r.getId(), r.getTank().getId(), r.getTank().getTankName(), r.getTank().getFuelType(),
                r.getRawDipMm(), r.getMeasuredVolumeLiters(), StaffDutyService.fullName(r.getRecordedByStaff().getUser()),
                r.getRecordedAt());
    }
}
