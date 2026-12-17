package org.enggis.fuelcast.service.config;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.enggis.fuelcast.service.constants.AppConstants;
import org.enggis.fuelcast.service.entity.*;
import org.enggis.fuelcast.service.enums.*;
import org.enggis.fuelcast.service.service.StaffDutyService;
import org.enggis.fuelcast.service.repository.*;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.*;
import java.time.temporal.ChronoUnit;
import java.util.Comparator;
import java.util.List;

@Component
@Slf4j
@RequiredArgsConstructor
public class SampleDatasetSeeder {

    private static final String SAMPLE_STATION_CODE = "FC-VJA-01";

    private final RoleRepository roleRepository;
    private final UserRepository userRepository;
    private final UserAuthRepository userAuthRepository;
    private final DistributorRepository distributorRepository;
    private final RetailerRepository retailerRepository;
    private final StationRepository stationRepository;
    private final FuelTankRepository fuelTankRepository;
    private final DispensingPointRepository dispensingPointRepository;
    private final TankSensorReadingRepository tankSensorReadingRepository;
    private final TankerRepository tankerRepository;
    private final RefillOrderRepository refillOrderRepository;
    private final StaffProfileRepository staffProfileRepository;
    private final ShiftConfigRepository shiftConfigRepository;
    private final ShiftAssignmentRepository shiftAssignmentRepository;
    private final OperationalAlertRepository operationalAlertRepository;
    private final DisputeTicketRepository disputeTicketRepository;
    private final PlatformSettingsRepository platformSettingsRepository;
    private final HolidaySurgeRuleRepository holidaySurgeRuleRepository;
    private final NotificationTemplateRepository notificationTemplateRepository;
    private final PasswordEncoder passwordEncoder;

    @Transactional
    public void seedIfEmpty() {
        String tenantId = AppConstants.DEFAULT_TENANT_ID;
        if (!distributorRepository.findAllByTenantIdAndIsDeletedFalse(tenantId).isEmpty()) {
            nameSamplePumps(tenantId);
            return;
        }

        RoleEntity adminRole = roleRepository.findByNameIgnoreCaseAndTenantIdAndIsDeletedFalse(AppConstants.ROLE_ADMIN, tenantId).orElseThrow();
        RoleEntity distRole = roleRepository.findByNameIgnoreCaseAndTenantIdAndIsDeletedFalse(AppConstants.ROLE_DISTRIBUTOR, tenantId).orElseThrow();
        RoleEntity retRole = roleRepository.findByNameIgnoreCaseAndTenantIdAndIsDeletedFalse(AppConstants.ROLE_RETAILER, tenantId).orElseThrow();
        RoleEntity staffRole = roleRepository.findByNameIgnoreCaseAndTenantIdAndIsDeletedFalse(AppConstants.ROLE_STAFF, tenantId).orElseThrow();

        // 1. Platform Admin
        createUserAndAuth("Aditya", "Reddy", "aditya.reddy@fuelcast.in", "+91 98480 00000",
                "Admin@2026", adminRole, null, null, null, false, tenantId);

        // 2. Distributor: Krishna Petroleum Logistics
        DistributorEntity distributor = distributorRepository.save(DistributorEntity.builder()
                .name("Krishna Petroleum Logistics")
                .code("KPL-VJA")
                .region("Vijayawada, AP")
                .contactPerson("Anil Varma")
                .phoneNumber("+91 98490 55443")
                .email("anil.varma@krishnapetroleum.in")
                .planTier("STANDARD")
                .maxPumpsQuota(40)
                .monthlyRatePerPump(BigDecimal.valueOf(449))
                .isActive(true)
                .tenantId(tenantId)
                .build());

        UserEntity distUser = createUserAndAuth("Anil", "Varma", "anil.varma@krishnapetroleum.in", "+91 98490 55443",
                "Distributor@2026", distRole, distributor.getId(), null, null, false, tenantId);
        distributor.setOwnerUserId(distUser.getId());
        distributorRepository.save(distributor);

        // 3. Retailer: Sharma Fuels Enterprise
        RetailerEntity retailer = retailerRepository.save(RetailerEntity.builder()
                .distributor(distributor)
                .ownerName("Ramesh Sharma")
                .businessName("Sharma Fuels Enterprise")
                .phoneNumber("+91 98765 43210")
                .email("ramesh@sharmafuels.in")
                .region("Vijayawada")
                .depotName("BPCL Kondapalli Depot")
                .subscriptionPlan(SubscriptionPlan.FREE)
                .maxStationsAllowed(3)
                .creditLimit(BigDecimal.valueOf(1500000))
                .creditStatus("ACTIVE_CREDIT")
                .isActive(true)
                .tenantId(tenantId)
                .build());

        UserEntity retUser = createUserAndAuth("Ramesh", "Sharma", "ramesh@sharmafuels.in", "+91 98765 43210",
                "Retailer@2026", retRole, distributor.getId(), retailer.getId(), null, false, tenantId);
        retailer.setOwnerUserId(retUser.getId());
        retailerRepository.save(retailer);

        // 4. Station: Sharma Fuels (Benz Circle) with 3 Ground Tanks (Diesel, Petrol, Power Petrol)
        StationEntity station = stationRepository.save(StationEntity.builder()
                .distributor(distributor)
                .retailer(retailer)
                .name("Sharma Fuels")
                .stationCode(SAMPLE_STATION_CODE)
                .address("Benz Circle, Bandar Road")
                .city("Vijayawada")
                .state("Andhra Pradesh")
                .latitude(16.5062)
                .longitude(80.6480)
                .depotName("BPCL Kondapalli Depot")
                .deliveryLeadDays(2)
                .officialEmail("dealer@sharmafuels.in")
                .pesoLicenseNumber("PESO/AP/VJA/2019/8812 (Valid till 31-Dec-2029)")
                .syncMode("AUTO_SYNC")
                .connectionStatus("LIVE")
                .lastPingAt(Instant.now())
                .telemetryActive(true)
                .isActive(true)
                .tenantId(tenantId)
                .build());

        FuelTankEntity dieselTank = createGroundTankWithPointsAndHistory(
                station, "Tank 1 (Main Diesel)", FuelType.DIESEL,
                BigDecimal.valueOf(4200), BigDecimal.valueOf(20000), BigDecimal.valueOf(3000),
                BigDecimal.valueOf(2000), "ATG-SN-4410", 3, "DSL-P", "Diesel Point", tenantId);

        FuelTankEntity petrolTank = createGroundTankWithPointsAndHistory(
                station, "Tank 2 (Regular Petrol)", FuelType.PETROL,
                BigDecimal.valueOf(8550), BigDecimal.valueOf(15000), BigDecimal.valueOf(2500),
                BigDecimal.valueOf(1740), "ATG-SN-4411", 2, "PTL-P", "Petrol Point", tenantId);

        createGroundTankWithPointsAndHistory(
                station, "Tank 3 (Speed Premium)", FuelType.POWER_PETROL,
                BigDecimal.valueOf(7900), BigDecimal.valueOf(10000), BigDecimal.valueOf(1500),
                BigDecimal.valueOf(440), "ATG-SN-4412", 2, "PWR-P", "Power Petrol Point", tenantId);

        nameSamplePumps(tenantId);

        // 5. Low-stock alert for Diesel Tank
        operationalAlertRepository.save(OperationalAlertEntity.builder()
                .distributor(distributor)
                .station(station)
                .tank(dieselTank)
                .severity(AlertSeverity.CRITICAL)
                .channel("IN_APP")
                .title("Critical Low Stock Alert: Tank 1 (Main Diesel)")
                .message("Current stock is 4,200 L (21%). Safe threshold of 3,000 L will be breached soon.")
                .resolved(false)
                .tenantId(tenantId)
                .build());

        // 6. Staff Onboarding & Shifts
        UserEntity staffUser = createUserAndAuth("Ravi", "Kumar", "ravi.staff@sharmafuels.in", "+91 98480 99999",
                "Staff@2026", staffRole, distributor.getId(), retailer.getId(), station.getId(), false, tenantId);

        StaffProfileEntity staffProfile = staffProfileRepository.save(StaffProfileEntity.builder()
                .user(staffUser)
                .retailer(retailer)
                .station(station)
                .employeeCode("EMP-101")
                .designation("Senior Pump Attendant")
                .preferredShiftType(ShiftType.MORNING)
                .joiningDate(LocalDate.now().minusMonths(6))
                .isBunkManager(false)
                .isActive(true)
                .tenantId(tenantId)
                .build());

        ShiftConfigEntity morningShift = shiftConfigRepository.save(ShiftConfigEntity.builder()
                .station(station).name("Morning Shift").shiftType(ShiftType.MORNING)
                .startTime(LocalTime.of(6, 0)).endTime(LocalTime.of(14, 0)).isOvernight(false)
                .isActive(true).tenantId(tenantId).build());

        shiftConfigRepository.save(ShiftConfigEntity.builder()
                .station(station).name("Evening Shift").shiftType(ShiftType.EVENING)
                .startTime(LocalTime.of(14, 0)).endTime(LocalTime.of(22, 0)).isOvernight(false)
                .isActive(true).tenantId(tenantId).build());

        shiftConfigRepository.save(ShiftConfigEntity.builder()
                .station(station).name("Night Shift").shiftType(ShiftType.NIGHT)
                .startTime(LocalTime.of(22, 0)).endTime(LocalTime.of(6, 0)).isOvernight(true)
                .isActive(true).tenantId(tenantId).build());

        DispensingPointEntity firstDieselPoint = dispensingPointRepository
                .findAllByTankIdAndTenantIdAndIsDeletedFalse(dieselTank.getId(), tenantId).getFirst();

        ZoneId stationZone = StaffDutyService.STATION_ZONE;
        LocalDate today = LocalDate.now(stationZone);
        shiftAssignmentRepository.save(ShiftAssignmentEntity.builder()
                .station(station)
                .shiftConfig(morningShift)
                .staffProfile(staffProfile)
                .dispensingPoint(firstDieselPoint)
                .shiftDate(today)
                .scheduledStartAt(ZonedDateTime.of(today, morningShift.getStartTime(), stationZone).toInstant())
                .scheduledEndAt(ZonedDateTime.of(today, morningShift.getEndTime(), stationZone).toInstant())
                .status(ShiftStatus.SCHEDULED)
                .tenantId(tenantId)
                .build());

        // 7. Tanker Fleet & Refill Orders & Dispute Ticket
        TankerEntity t1 = tankerRepository.save(TankerEntity.builder()
                .distributor(distributor).registrationNumber("AP16 TX 2690").totalCapacityLiters(16000)
                .compartmentsLiters(List.of(4000, 4000, 4000, 4000))
                .assignedDriverName("K. Subba Rao").assignedDriverPhone("+91 98481 11223")
                .status(TankerStatus.AVAILABLE).currentMission("Free at depot standby").isActive(true).tenantId(tenantId).build());

        tankerRepository.save(TankerEntity.builder()
                .distributor(distributor).registrationNumber("AP16 TX 3390").totalCapacityLiters(16000)
                .compartmentsLiters(List.of(4000, 4000, 4000, 4000))
                .assignedDriverName("B. Srinivas").assignedDriverPhone("+91 98482 99881")
                .status(TankerStatus.ON_THE_WAY).currentMission("Amaravathi Express - Kaza Toll").isActive(true).tenantId(tenantId).build());

        RefillOrderEntity pendingOrder = refillOrderRepository.save(RefillOrderEntity.builder()
                .orderCode("ORD-2026-8841").distributor(distributor).retailer(retailer).station(station).tank(dieselTank)
                .fuelType(FuelType.DIESEL).requestedQuantityLiters(BigDecimal.valueOf(12000))
                .approvedQuantityLiters(BigDecimal.valueOf(12000)).status(RefillOrderStatus.RETAILER_REQUEST)
                .urgency(OrderUrgency.CRITICAL).scheduledDate(LocalDate.now().plusDays(1)).tenantId(tenantId).build());

        refillOrderRepository.save(RefillOrderEntity.builder()
                .orderCode("ORD-2026-8790").distributor(distributor).retailer(retailer).station(station).tank(petrolTank)
                .fuelType(FuelType.PETROL).requestedQuantityLiters(BigDecimal.valueOf(12000))
                .approvedQuantityLiters(BigDecimal.valueOf(12000)).deliveredQuantityLiters(BigDecimal.valueOf(11880))
                .varianceLiters(BigDecimal.valueOf(-120)).status(RefillOrderStatus.DELIVERED)
                .urgency(OrderUrgency.NORMAL).assignedTanker(t1).scheduledDate(LocalDate.now().minusDays(2))
                .deliveredAt(Instant.now().minus(2, ChronoUnit.DAYS)).challanNumber("CHL-2026-8790").tenantId(tenantId).build());

        disputeTicketRepository.save(DisputeTicketEntity.builder()
                .ticketCode("TKT-2026-104").distributor(distributor).retailer(retailer).station(station).refillOrder(pendingOrder)
                .tankerRegistration("AP16 TX 2690").driverName("K. Subba Rao").driverPhone("+91 98481 11223")
                .category(DisputeCategory.TANKER_DELAY).severity(OrderUrgency.CRITICAL).status(DisputeStatus.ACTION_REQUIRED)
                .description("Diesel stock is down to 4,200 L (<2 days). Urgent priority offloading needed.")
                .retailerRequestedAction("Immediate ETA update and priority offloading upon arrival.")
                .creditCompensated(BigDecimal.ZERO).tenantId(tenantId).build());

        // 8. Default Platform Settings, Surge Rules & Notification Templates
        platformSettingsRepository.save(PlatformSettingsEntity.builder().tenantId(tenantId).build());
        holidaySurgeRuleRepository.save(HolidaySurgeRuleEntity.builder()
                .eventName("Sankranti Highway Exodus").startDate(LocalDate.of(2027, 1, 13))
                .endDate(LocalDate.of(2027, 1, 16)).demandMultiplier(1.35)
                .scope("Highway Corridors").fuelTypes("Petrol & Diesel").isActive(true).tenantId(tenantId).build());
        notificationTemplateRepository.save(NotificationTemplateEntity.builder()
                .templateType("LOW_STOCK_WARNING").language("EN").title("FuelCast Stock Warning")
                .messageBody("*FuelCast Stock Warning* for {{stationName}} - {{tankName}} ({{daysLeft}} days left)")
                .isActive(true).tenantId(tenantId).build());

        log.info("Seeded FuelCast sample dataset with 3 ground tanks, dispensing points, and 7-day sensor history.");
    }

    /**
     * Groups the sample station's nozzles into pumps (two per pump) so the duty roster has pumps to show.
     * Only touches the sample station, and only while none of its nozzles has a dispensing unit yet.
     */
    private void nameSamplePumps(String tenantId) {
        stationRepository.findAllByTenantIdAndIsDeletedFalse(tenantId).stream()
                .filter(s -> SAMPLE_STATION_CODE.equals(s.getStationCode()))
                .findFirst()
                .ifPresent(station -> {
                    List<DispensingPointEntity> points = dispensingPointRepository
                            .findAllByStationIdAndTenantIdAndIsDeletedFalse(station.getId(), tenantId).stream()
                            .sorted(Comparator.comparing(DispensingPointEntity::getPointCode))
                            .toList();
                    if (points.stream().anyMatch(p -> p.getDispensingUnitName() != null
                            && !p.getDispensingUnitName().isBlank())) {
                        return;
                    }
                    for (int i = 0; i < points.size(); i++) {
                        points.get(i).setDispensingUnitName("Pump %02d".formatted(i / 2 + 1));
                    }
                    dispensingPointRepository.saveAll(points);
                });
    }

    private FuelTankEntity createGroundTankWithPointsAndHistory(
            StationEntity station, String tankName, FuelType fuelType,
            BigDecimal currentVol, BigDecimal capacity, BigDecimal buffer, BigDecimal dailySales,
            String probeCode, int nozzleCount, String codePrefix, String pointPrefix, String tenantId) {

        FuelTankEntity tank = fuelTankRepository.save(FuelTankEntity.builder()
                .station(station)
                .tankName(tankName)
                .fuelType(fuelType)
                .currentVolumeLiters(currentVol)
                .capacityLiters(capacity)
                .minSafeBufferLiters(buffer)
                .avgDailySalesLiters(dailySales)
                .probeCode(probeCode)
                .configuredNozzleCount(nozzleCount)
                .lastDipSyncAt(Instant.now())
                .isActive(true)
                .tenantId(tenantId)
                .build());

        for (int i = 1; i <= nozzleCount; i++) {
            dispensingPointRepository.save(DispensingPointEntity.builder()
                    .station(station)
                    .tank(tank)
                    .pointCode(codePrefix + i)
                    .name(pointPrefix + " " + i)
                    .fuelType(fuelType)
                    .currentTotalizerLiters(BigDecimal.valueOf(10000L + (i * 1500L)))
                    .isActive(true)
                    .tenantId(tenantId)
                    .build());
        }

        // Seed 7 days of daily ATG sensor readings leading up to currentVol
        for (int daysAgo = 6; daysAgo >= 0; daysAgo--) {
            BigDecimal simulatedVol = currentVol.add(dailySales.multiply(BigDecimal.valueOf(daysAgo))).min(capacity);
            tankSensorReadingRepository.save(TankSensorReadingEntity.builder()
                    .station(station)
                    .tank(tank)
                    .probeCode(probeCode)
                    .measuredVolumeLiters(simulatedVol)
                    .ullageLiters(capacity.subtract(simulatedVol).max(BigDecimal.ZERO))
                    .temperatureCelsius(28.0 + (daysAgo % 3) * 0.4)
                    .waterLevelMm(0.0)
                    .sensorSource("ATG_SENSOR")
                    .recordedAt(Instant.now().minus(daysAgo, ChronoUnit.DAYS))
                    .tenantId(tenantId)
                    .build());
        }
        return tank;
    }

    private UserEntity createUserAndAuth(
            String first, String last, String email, String phone, String rawPassword,
            RoleEntity role, java.util.UUID distributorId, java.util.UUID retailerId,
            java.util.UUID stationId, boolean bunkManager, String tenantId) {
        UserEntity user = userRepository.save(UserEntity.builder()
                .firstName(first).lastName(last).email(email).phoneNumber(phone)
                .role(role).distributorId(distributorId).retailerId(retailerId)
                .assignedStationId(stationId).isBunkManager(bunkManager).isActive(true).tenantId(tenantId).build());
        userAuthRepository.save(UserAuthEntity.builder()
                .userName(email).firstName(first).lastName(last)
                .encodedPassword(passwordEncoder.encode(rawPassword)).user(user).roleEntity(role)
                .isActivated(true).isActive(true).tenantId(tenantId).build());
        return user;
    }
}

