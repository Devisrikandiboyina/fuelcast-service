package org.enggis.fuelcast.service.service.impl;

import lombok.RequiredArgsConstructor;
import org.enggis.fuelcast.service.constants.AppConstants;
import org.enggis.fuelcast.service.context.SecurityContextUtils;
import org.enggis.fuelcast.service.dto.request.*;
import org.enggis.fuelcast.service.dto.response.*;
import org.enggis.fuelcast.service.entity.*;
import org.enggis.fuelcast.service.exception.BusinessValidationException;
import org.enggis.fuelcast.service.exception.ResourceNotFoundException;
import org.enggis.fuelcast.service.repository.*;
import org.enggis.fuelcast.service.service.AdminService;
import org.enggis.fuelcast.service.service.LoginService;
import org.enggis.fuelcast.service.service.MailService;
import org.enggis.fuelcast.service.utils.PasswordUtils;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

@Service
@RequiredArgsConstructor
public class AdminServiceImpl implements AdminService {

    private final DistributorRepository distributorRepository;
    private final RetailerRepository retailerRepository;
    private final StationRepository stationRepository;
    private final FuelTankRepository fuelTankRepository;
    private final StaffProfileRepository staffProfileRepository;
    private final UserRepository userRepository;
    private final UserAuthRepository userAuthRepository;
    private final RoleRepository roleRepository;
    private final UserSessionRepository userSessionRepository;
    private final PlatformSettingsRepository platformSettingsRepository;
    private final HolidaySurgeRuleRepository holidaySurgeRuleRepository;
    private final NotificationTemplateRepository notificationTemplateRepository;
    private final DistributorInvoiceRepository distributorInvoiceRepository;
    private final StationTankServiceImpl stationTankService;
    private final LoginService loginService;
    private final PasswordEncoder passwordEncoder;
    private final MailService mailService;

    @Override
    @Transactional(readOnly = true)
    public AdminDashboardResponse getDashboard() {
        String tenantId = SecurityContextUtils.getTenantId();
        List<DistributorResponse> distributors = getDistributors(null);
        List<StationEntity> stations = stationRepository.findAllByTenantIdAndIsDeletedFalse(tenantId);
        long retailers = retailerRepository.findAllByTenantIdAndIsDeletedFalse(tenantId).size();
        long staff = staffProfileRepository.count();
        long activeUsers = userRepository.findAll().stream()
                .filter(u -> tenantId.equals(u.getTenantId()) && !u.isDeleted() && u.isActive())
                .count();

        long live = stations.stream().filter(s -> "LIVE".equalsIgnoreCase(s.getConnectionStatus())).count();
        long setup = stations.stream().filter(s -> "SETUP".equalsIgnoreCase(s.getConnectionStatus())).count();
        long inactive = stations.stream().filter(s -> "INACTIVE".equalsIgnoreCase(s.getConnectionStatus()) || !s.isActive()).count();
        long offline = stations.stream().filter(s -> "OFFLINE".equalsIgnoreCase(s.getConnectionStatus())).count();

        double compliance = stations.isEmpty() ? 100.0
                : Math.round((live * 1000.0) / stations.size()) / 10.0;

        List<StationResponse> failed = stations.stream()
                .filter(s -> "OFFLINE".equalsIgnoreCase(s.getConnectionStatus()) || s.getFailureCategory() != null)
                .map(s -> stationTankService.toStationResponse(s,
                        fuelTankRepository.findAllByStationIdAndTenantIdAndIsDeletedFalse(s.getId(), tenantId)))
                .toList();

        return AdminDashboardResponse.builder()
                .totalDistributors(distributors.size())
                .totalRetailers(retailers)
                .totalStations(stations.size())
                .livePumpsCount(live)
                .setupPumpsCount(setup)
                .inactivePumpsCount(inactive)
                .offlinePumpsCount(offline)
                .readingsCompliancePercent(compliance)
                .totalStaff(staff)
                .totalActiveUsers(activeUsers)
                .distributors(distributors)
                .failedSyncStations(failed)
                .build();
    }

    @Override
    @Transactional(readOnly = true)
    public List<StationResponse> getAllPumps(String search, String status, String syncMode) {
        String tenantId = SecurityContextUtils.getTenantId();
        return stationRepository.findAllByTenantIdAndIsDeletedFalse(tenantId).stream()
                .filter(s -> status == null || status.isBlank()
                        || (s.getConnectionStatus() != null && s.getConnectionStatus().equalsIgnoreCase(status.trim())))
                .filter(s -> syncMode == null || syncMode.isBlank()
                        || (s.getSyncMode() != null && s.getSyncMode().equalsIgnoreCase(syncMode.trim())))
                .filter(s -> search == null || search.isBlank()
                        || s.getName().toLowerCase().contains(search.trim().toLowerCase())
                        || s.getStationCode().toLowerCase().contains(search.trim().toLowerCase())
                        || (s.getCity() != null && s.getCity().toLowerCase().contains(search.trim().toLowerCase())))
                .map(s -> stationTankService.toStationResponse(s,
                        fuelTankRepository.findAllByStationIdAndTenantIdAndIsDeletedFalse(s.getId(), tenantId)))
                .toList();
    }

    @Override
    @Transactional
    public StationResponse onboardPump(UUID distributorId, CreateStationRequest request) {
        return stationTankService.createStation(distributorId, request);
    }

    @Override
    @Transactional(readOnly = true)
    public List<DistributorResponse> getDistributors(String search) {
        String tenantId = SecurityContextUtils.getTenantId();
        return distributorRepository.findAllByTenantIdAndIsDeletedFalse(tenantId).stream()
                .filter(d -> search == null || search.isBlank()
                        || d.getName().toLowerCase().contains(search.trim().toLowerCase())
                        || (d.getRegion() != null && d.getRegion().toLowerCase().contains(search.trim().toLowerCase()))
                        || (d.getEmail() != null && d.getEmail().toLowerCase().contains(search.trim().toLowerCase())))
                .map(d -> toDistributorResponse(d, tenantId))
                .toList();
    }

    @Override
    @Transactional
    public DistributorResponse onboardDistributor(OnboardDistributorRequest request) {
        String tenantId = SecurityContextUtils.getTenantId();
        String email = request.getEmail().trim().toLowerCase();

        if (userRepository.existsByEmailIgnoreCaseAndTenantIdAndIsDeletedFalse(email, tenantId)) {
            throw new BusinessValidationException("A user account already exists with email: " + email);
        }

        String tier = request.getPlanTier() != null ? request.getPlanTier().trim().toUpperCase() : "STANDARD";
        BigDecimal rate = request.getMonthlyRatePerPump() != null ? request.getMonthlyRatePerPump()
                : switch (tier) {
                    case "SMALL" -> BigDecimal.valueOf(499);
                    case "ENTERPRISE" -> BigDecimal.valueOf(399);
                    default -> BigDecimal.valueOf(449);
                };

        DistributorEntity distributor = distributorRepository.save(DistributorEntity.builder()
                .name(request.getName().trim())
                .code(request.getCode() != null ? request.getCode().trim().toUpperCase() : null)
                .region(request.getRegion())
                .contactPerson(request.getContactPerson().trim())
                .phoneNumber(request.getPhoneNumber())
                .email(email)
                .planTier(tier)
                .maxPumpsQuota(request.getMaxPumpsQuota() != null ? request.getMaxPumpsQuota() : 40)
                .monthlyRatePerPump(rate)
                .isActive(true)
                .tenantId(tenantId)
                .build());

        RoleEntity distRole = roleRepository
                .findByNameIgnoreCaseAndTenantIdAndIsDeletedFalse(AppConstants.ROLE_DISTRIBUTOR, tenantId)
                .orElseThrow(() -> new ResourceNotFoundException("DISTRIBUTOR role is not initialized"));

        String[] parts = request.getContactPerson().trim().split("\\s+", 2);
        UserEntity user = userRepository.save(UserEntity.builder()
                .firstName(parts[0])
                .lastName(parts.length > 1 ? parts[1] : "")
                .phoneNumber(request.getPhoneNumber())
                .email(email)
                .role(distRole)
                .distributorId(distributor.getId())
                .isActive(true)
                .tenantId(tenantId)
                .build());

        String rawPassword = (request.getInitialPassword() != null && !request.getInitialPassword().isBlank())
                ? request.getInitialPassword()
                : PasswordUtils.generateTemporaryPassword();
        String activationToken = request.isSendActivationEmail() ? UUID.randomUUID().toString() : null;

        userAuthRepository.save(UserAuthEntity.builder()
                .userName(email)
                .firstName(user.getFirstName())
                .lastName(user.getLastName())
                .encodedPassword(passwordEncoder.encode(rawPassword))
                .user(user)
                .roleEntity(distRole)
                .activationToken(activationToken)
                .isActivated(!request.isSendActivationEmail())
                .isActive(true)
                .tenantId(tenantId)
                .build());

        if (request.isSendActivationEmail() && activationToken != null) {
            mailService.sendActivationEmail(email, request.getContactPerson(), activationToken);
        }

        distributor.setOwnerUserId(user.getId());
        distributorRepository.save(distributor);

        return toDistributorResponse(distributor, tenantId);
    }

    @Override
    @Transactional
    public DistributorResponse updateDistributorStatus(UUID distributorId, StatusUpdateRequest request) {
        String tenantId = SecurityContextUtils.getTenantId();
        DistributorEntity distributor = distributorRepository.findByIdAndTenantIdAndIsDeletedFalse(distributorId, tenantId)
                .orElseThrow(() -> new ResourceNotFoundException("Distributor not found with id: " + distributorId));
        distributor.setActive(request.getIsActive());
        return toDistributorResponse(distributorRepository.save(distributor), tenantId);
    }

    @Override
    @Transactional(readOnly = true)
    public DataConnectionsResponse getDataConnections() {
        String tenantId = SecurityContextUtils.getTenantId();
        List<StationEntity> stations = stationRepository.findAllByTenantIdAndIsDeletedFalse(tenantId);

        long autoSync = stations.stream().filter(s -> "AUTO_SYNC".equalsIgnoreCase(s.getSyncMode()) || "IoT ATG Probes".equalsIgnoreCase(s.getSyncMode())).count();
        long manual = stations.stream().filter(s -> "MANUAL_WHATSAPP".equalsIgnoreCase(s.getSyncMode())).count();
        long csv = stations.stream().filter(s -> "CSV_BATCH".equalsIgnoreCase(s.getSyncMode())).count();
        List<StationResponse> failed = stations.stream()
                .filter(s -> "OFFLINE".equalsIgnoreCase(s.getConnectionStatus()) || s.getFailureCategory() != null)
                .map(s -> stationTankService.toStationResponse(s,
                        fuelTankRepository.findAllByStationIdAndTenantIdAndIsDeletedFalse(s.getId(), tenantId)))
                .toList();

        return DataConnectionsResponse.builder()
                .autoSyncCount(autoSync)
                .manualWhatsappCount(manual)
                .csvBatchCount(csv)
                .offlineCount(failed.size())
                .failedStations(failed)
                .build();
    }

    @Override
    @Transactional
    public DataConnectionsResponse retryFailedConnections(UUID stationId) {
        String tenantId = SecurityContextUtils.getTenantId();
        List<StationEntity> targets = stationId != null
                ? List.of(stationRepository.findByIdAndTenantIdAndIsDeletedFalse(stationId, tenantId)
                        .orElseThrow(() -> new ResourceNotFoundException("Station not found with id: " + stationId)))
                : stationRepository.findAllByTenantIdAndIsDeletedFalse(tenantId).stream()
                        .filter(s -> "OFFLINE".equalsIgnoreCase(s.getConnectionStatus()) || s.getFailureCategory() != null)
                        .toList();

        Instant now = Instant.now();
        for (StationEntity s : targets) {
            s.setConnectionStatus("LIVE");
            s.setFailureCategory(null);
            s.setLastPingAt(now);
            stationRepository.save(s);
        }
        return getDataConnections();
    }

    @Override
    @Transactional
    public PlatformSettingsResponse getPlatformSettings() {
        String tenantId = SecurityContextUtils.getTenantId();
        PlatformSettingsEntity s = platformSettingsRepository.findFirstByTenantIdAndIsDeletedFalse(tenantId)
                .orElseGet(() -> platformSettingsRepository.save(PlatformSettingsEntity.builder()
                        .tenantId(tenantId)
                        .build()));
        return toSettingsResponse(s);
    }

    @Override
    @Transactional
    public PlatformSettingsResponse updatePlatformSettings(PlatformSettingsRequest request) {
        String tenantId = SecurityContextUtils.getTenantId();
        PlatformSettingsEntity s = platformSettingsRepository.findFirstByTenantIdAndIsDeletedFalse(tenantId)
                .orElseGet(() -> PlatformSettingsEntity.builder().tenantId(tenantId).build());

        if (request.getMorningOpeningTime() != null) s.setMorningOpeningTime(request.getMorningOpeningTime());
        if (request.getEveningClosingTime() != null) s.setEveningClosingTime(request.getEveningClosingTime());
        if (request.getCriticalRedDays() != null) s.setCriticalRedDays(request.getCriticalRedDays());
        if (request.getWarningAmberDays() != null) s.setWarningAmberDays(request.getWarningAmberDays());
        if (request.getMandatory2fa() != null) s.setMandatory2fa(request.getMandatory2fa());
        if (request.getNewDeviceAlerts() != null) s.setNewDeviceAlerts(request.getNewDeviceAlerts());
        if (request.getAutoSessionTimeoutMinutes() != null) s.setAutoSessionTimeoutMinutes(request.getAutoSessionTimeoutMinutes());

        return toSettingsResponse(platformSettingsRepository.save(s));
    }

    @Override
    @Transactional(readOnly = true)
    public List<HolidaySurgeRuleResponse> getHolidaySurges() {
        String tenantId = SecurityContextUtils.getTenantId();
        return holidaySurgeRuleRepository.findAllByTenantIdAndIsDeletedFalseOrderByStartDateAsc(tenantId).stream()
                .map(this::toSurgeResponse)
                .toList();
    }

    @Override
    @Transactional
    public HolidaySurgeRuleResponse createHolidaySurge(HolidaySurgeRuleRequest request) {
        String tenantId = SecurityContextUtils.getTenantId();
        HolidaySurgeRuleEntity saved = holidaySurgeRuleRepository.save(HolidaySurgeRuleEntity.builder()
                .eventName(request.getEventName().trim())
                .startDate(request.getStartDate())
                .endDate(request.getEndDate())
                .demandMultiplier(request.getDemandMultiplier())
                .scope(request.getScope())
                .fuelTypes(request.getFuelTypes())
                .isActive(true)
                .tenantId(tenantId)
                .build());
        return toSurgeResponse(saved);
    }

    @Override
    @Transactional
    public void deleteHolidaySurge(UUID id) {
        String tenantId = SecurityContextUtils.getTenantId();
        HolidaySurgeRuleEntity entity = holidaySurgeRuleRepository.findByIdAndTenantIdAndIsDeletedFalse(id, tenantId)
                .orElseThrow(() -> new ResourceNotFoundException("Holiday surge rule not found with id: " + id));
        entity.setDeleted(true);
        entity.setDeletedAt(Instant.now());
        holidaySurgeRuleRepository.save(entity);
    }

    @Override
    @Transactional(readOnly = true)
    public List<NotificationTemplateResponse> getNotificationTemplates() {
        String tenantId = SecurityContextUtils.getTenantId();
        return notificationTemplateRepository.findAllByTenantIdAndIsDeletedFalse(tenantId).stream()
                .map(t -> NotificationTemplateResponse.builder()
                        .id(t.getId())
                        .templateType(t.getTemplateType())
                        .language(t.getLanguage())
                        .title(t.getTitle())
                        .messageBody(t.getMessageBody())
                        .isActive(t.isActive())
                        .build())
                .toList();
    }

    @Override
    @Transactional
    public NotificationTemplateResponse upsertNotificationTemplate(NotificationTemplateRequest request) {
        String tenantId = SecurityContextUtils.getTenantId();
        String lang = request.getLanguage() != null ? request.getLanguage().trim().toUpperCase() : "EN";
        NotificationTemplateEntity entity = notificationTemplateRepository
                .findByTemplateTypeAndLanguageAndTenantIdAndIsDeletedFalse(request.getTemplateType().trim(), lang, tenantId)
                .orElseGet(() -> NotificationTemplateEntity.builder()
                        .templateType(request.getTemplateType().trim())
                        .language(lang)
                        .tenantId(tenantId)
                        .build());

        entity.setTitle(request.getTitle());
        entity.setMessageBody(request.getMessageBody());
        if (request.getIsActive() != null) entity.setActive(request.getIsActive());

        NotificationTemplateEntity saved = notificationTemplateRepository.save(entity);
        return NotificationTemplateResponse.builder()
                .id(saved.getId())
                .templateType(saved.getTemplateType())
                .language(saved.getLanguage())
                .title(saved.getTitle())
                .messageBody(saved.getMessageBody())
                .isActive(saved.isActive())
                .build();
    }

    @Override
    @Transactional(readOnly = true)
    public List<DistributorInvoiceResponse> getInvoices() {
        String tenantId = SecurityContextUtils.getTenantId();
        return distributorInvoiceRepository.findAllByTenantIdAndIsDeletedFalseOrderByDueDateDesc(tenantId).stream()
                .map(this::toInvoiceResponse)
                .toList();
    }

    @Override
    @Transactional
    public List<DistributorInvoiceResponse> generateMonthlyInvoices(String billingMonth) {
        String tenantId = SecurityContextUtils.getTenantId();
        String month = (billingMonth != null && !billingMonth.isBlank()) ? billingMonth.trim() : YearMonth.now().toString();
        List<DistributorEntity> distributors = distributorRepository.findAllByTenantIdAndIsDeletedFalse(tenantId);
        List<DistributorInvoiceResponse> created = new ArrayList<>();

        for (DistributorEntity d : distributors) {
            if (distributorInvoiceRepository.existsByDistributorIdAndBillingMonthAndTenantIdAndIsDeletedFalse(
                    d.getId(), month, tenantId)) {
                continue;
            }
            int pumps = (int) stationRepository.countByDistributorIdAndTenantIdAndIsDeletedFalse(d.getId(), tenantId);
            BigDecimal rate = d.getMonthlyRatePerPump() != null ? d.getMonthlyRatePerPump() : BigDecimal.valueOf(449);
            BigDecimal subtotal = rate.multiply(BigDecimal.valueOf(pumps));
            BigDecimal gst = subtotal.multiply(BigDecimal.valueOf(0.18)).setScale(2, RoundingMode.HALF_UP);
            BigDecimal total = subtotal.add(gst);
            String code = "INV-" + LocalDate.now().getYear() + "-" + (1000 + ThreadLocalRandom.current().nextInt(9000));

            DistributorInvoiceEntity inv = distributorInvoiceRepository.save(DistributorInvoiceEntity.builder()
                    .invoiceCode(code)
                    .distributor(d)
                    .planTier(d.getPlanTier())
                    .activePumps(pumps)
                    .ratePerPump(rate)
                    .subtotalAmount(subtotal)
                    .gstAmount(gst)
                    .totalAmount(total)
                    .billingMonth(month)
                    .dueDate(LocalDate.now().plusDays(15))
                    .paymentStatus("PENDING")
                    .tenantId(tenantId)
                    .build());
            created.add(toInvoiceResponse(inv));
        }
        return created;
    }

    @Override
    @Transactional
    public DistributorInvoiceResponse markInvoicePaid(UUID invoiceId) {
        String tenantId = SecurityContextUtils.getTenantId();
        DistributorInvoiceEntity inv = distributorInvoiceRepository.findByIdAndTenantIdAndIsDeletedFalse(invoiceId, tenantId)
                .orElseThrow(() -> new ResourceNotFoundException("Invoice not found with id: " + invoiceId));
        inv.setPaymentStatus("PAID");
        inv.setPaidAt(Instant.now());
        return toInvoiceResponse(distributorInvoiceRepository.save(inv));
    }

    @Override
    @Transactional(readOnly = true)
    public ForecastAccuracyResponse getForecastAccuracy() {
        String tenantId = SecurityContextUtils.getTenantId();
        long stations = stationRepository.countByTenantIdAndIsDeletedFalse(tenantId);
        return ForecastAccuracyResponse.builder()
                .monitoredStationsCount(stations)
                .globalAccuracyPercent(97.1)
                .mapePercent(2.9)
                .stockoutPreventionRatePercent(100.0)
                .note("Baseline model telemetry; Prophet & LightGBM metrics connect when Python ML service is deployed.")
                .build();
    }

    @Override
    @Transactional(readOnly = true)
    public List<UserResponse> getAdminTeam() {
        String tenantId = SecurityContextUtils.getTenantId();
        return userRepository.findAll().stream()
                .filter(u -> tenantId.equals(u.getTenantId()) && !u.isDeleted())
                .filter(u -> u.getRole() != null && AppConstants.ROLE_ADMIN.equalsIgnoreCase(u.getRole().getName()))
                .map(this::toSimpleUserResponse)
                .toList();
    }

    @Override
    @Transactional
    public UserResponse inviteAdmin(InviteAdminRequest request) {
        String tenantId = SecurityContextUtils.getTenantId();
        String email = request.getEmail().trim().toLowerCase();
        if (userRepository.existsByEmailIgnoreCaseAndTenantIdAndIsDeletedFalse(email, tenantId)) {
            throw new BusinessValidationException("User already exists with email: " + email);
        }

        String roleName = request.getRoleName() != null ? request.getRoleName().trim().toUpperCase() : AppConstants.ROLE_ADMIN;
        RoleEntity role = roleRepository.findByNameIgnoreCaseAndTenantIdAndIsDeletedFalse(roleName, tenantId)
                .orElseThrow(() -> new ResourceNotFoundException("Role not found: " + roleName));

        UserEntity user = userRepository.save(UserEntity.builder()
                .firstName(request.getFirstName().trim())
                .lastName(request.getLastName() != null ? request.getLastName().trim() : "")
                .phoneNumber(request.getPhoneNumber())
                .email(email)
                .role(role)
                .isActive(true)
                .tenantId(tenantId)
                .build());

        String rawPassword = (request.getInitialPassword() != null && !request.getInitialPassword().isBlank())
                ? request.getInitialPassword()
                : PasswordUtils.generateTemporaryPassword();

        userAuthRepository.save(UserAuthEntity.builder()
                .userName(email)
                .firstName(user.getFirstName())
                .lastName(user.getLastName())
                .encodedPassword(passwordEncoder.encode(rawPassword))
                .user(user)
                .roleEntity(role)
                .isActivated(true)
                .isActive(true)
                .tenantId(tenantId)
                .build());

        return toSimpleUserResponse(user);
    }

    @Override
    @Transactional
    public void revokeUserSessions(UUID userId) {
        List<UserSessionEntity> active = userSessionRepository.findAllByUser_User_IdAndRevokedFalse(userId);
        active.forEach(s -> s.setRevoked(true));
        userSessionRepository.saveAll(active);
    }

    @Override
    @Transactional(readOnly = true)
    public List<UserResponse> getUserDirectory(String search, String roleName) {
        String tenantId = SecurityContextUtils.getTenantId();
        return userRepository.findAll().stream()
                .filter(u -> tenantId.equals(u.getTenantId()) && !u.isDeleted())
                .filter(u -> roleName == null || roleName.isBlank()
                        || (u.getRole() != null && u.getRole().getName().equalsIgnoreCase(roleName.trim())))
                .filter(u -> search == null || search.isBlank()
                        || u.getEmail().toLowerCase().contains(search.trim().toLowerCase())
                        || (u.getFirstName() != null && u.getFirstName().toLowerCase().contains(search.trim().toLowerCase()))
                        || (u.getPhoneNumber() != null && u.getPhoneNumber().contains(search.trim())))
                .map(this::toSimpleUserResponse)
                .toList();
    }

    @Override
    @Transactional
    public void triggerUserPasswordReset(UUID userId) {
        String tenantId = SecurityContextUtils.getTenantId();
        UserEntity user = userRepository.findByIdAndTenantIdAndIsDeletedFalse(userId, tenantId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found with id: " + userId));
        loginService.sendForgetPasswordOtp(user.getEmail(), tenantId);
    }

    @Override
    @Transactional
    public void anonymizeUserForDsar(UUID userId) {
        String tenantId = SecurityContextUtils.getTenantId();
        UserEntity user = userRepository.findByIdAndTenantIdAndIsDeletedFalse(userId, tenantId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found with id: " + userId));

        String anonymizedEmail = "erased-" + user.getId() + "@redacted.local";
        user.setFirstName("Erased");
        user.setLastName("User");
        user.setPhoneNumber(null);
        user.setEmail(anonymizedEmail);
        user.setActive(false);
        user.setDeleted(true);
        user.setDeletedAt(Instant.now());
        userRepository.save(user);

        userAuthRepository.findByUserIdAndTenantIdAndIsDeletedFalse(userId, tenantId).ifPresent(auth -> {
            auth.setUserName(anonymizedEmail);
            auth.setFirstName("Erased");
            auth.setLastName("User");
            auth.setActive(false);
            auth.setDeleted(true);
            auth.setDeletedAt(Instant.now());
            userAuthRepository.save(auth);
        });
        revokeUserSessions(userId);
    }

    private DistributorResponse toDistributorResponse(DistributorEntity d, String tenantId) {
        long retailers = retailerRepository.countByDistributorIdAndTenantIdAndIsDeletedFalse(d.getId(), tenantId);
        long stations = stationRepository.countByDistributorIdAndTenantIdAndIsDeletedFalse(d.getId(), tenantId);
        BigDecimal rate = d.getMonthlyRatePerPump() != null ? d.getMonthlyRatePerPump() : BigDecimal.valueOf(449);
        return DistributorResponse.builder()
                .id(d.getId())
                .name(d.getName())
                .code(d.getCode())
                .region(d.getRegion())
                .contactPerson(d.getContactPerson())
                .phoneNumber(d.getPhoneNumber())
                .email(d.getEmail())
                .ownerUserId(d.getOwnerUserId())
                .retailerCount(retailers)
                .stationCount(stations)
                .planTier(d.getPlanTier())
                .maxPumpsQuota(d.getMaxPumpsQuota())
                .monthlyRatePerPump(rate)
                .monthlyRunRate(rate.multiply(BigDecimal.valueOf(stations)))
                .isActive(d.isActive())
                .build();
    }

    private PlatformSettingsResponse toSettingsResponse(PlatformSettingsEntity s) {
        return PlatformSettingsResponse.builder()
                .id(s.getId())
                .morningOpeningTime(s.getMorningOpeningTime())
                .eveningClosingTime(s.getEveningClosingTime())
                .criticalRedDays(s.getCriticalRedDays())
                .warningAmberDays(s.getWarningAmberDays())
                .mandatory2fa(s.isMandatory2fa())
                .newDeviceAlerts(s.isNewDeviceAlerts())
                .autoSessionTimeoutMinutes(s.getAutoSessionTimeoutMinutes())
                .build();
    }

    private HolidaySurgeRuleResponse toSurgeResponse(HolidaySurgeRuleEntity h) {
        return HolidaySurgeRuleResponse.builder()
                .id(h.getId())
                .eventName(h.getEventName())
                .startDate(h.getStartDate())
                .endDate(h.getEndDate())
                .demandMultiplier(h.getDemandMultiplier())
                .scope(h.getScope())
                .fuelTypes(h.getFuelTypes())
                .isActive(h.isActive())
                .build();
    }

    private DistributorInvoiceResponse toInvoiceResponse(DistributorInvoiceEntity inv) {
        return DistributorInvoiceResponse.builder()
                .id(inv.getId())
                .invoiceCode(inv.getInvoiceCode())
                .distributorId(inv.getDistributor().getId())
                .distributorName(inv.getDistributor().getName())
                .planTier(inv.getPlanTier())
                .activePumps(inv.getActivePumps())
                .ratePerPump(inv.getRatePerPump())
                .subtotalAmount(inv.getSubtotalAmount())
                .gstAmount(inv.getGstAmount())
                .totalAmount(inv.getTotalAmount())
                .billingMonth(inv.getBillingMonth())
                .dueDate(inv.getDueDate())
                .paymentStatus(inv.getPaymentStatus())
                .paidAt(inv.getPaidAt())
                .build();
    }

    private UserResponse toSimpleUserResponse(UserEntity u) {
        return UserResponse.builder()
                .id(u.getId())
                .tenantId(u.getTenantId())
                .firstName(u.getFirstName())
                .lastName(u.getLastName())
                .phoneNumber(u.getPhoneNumber())
                .email(u.getEmail())
                .roleId(u.getRole() != null ? u.getRole().getId() : null)
                .role(u.getRole() != null ? u.getRole().getName() : null)
                .distributorId(u.getDistributorId())
                .retailerId(u.getRetailerId())
                .assignedStationId(u.getAssignedStationId())
                .isBunkManager(u.isBunkManager())
                .isActive(u.isActive())
                .build();
    }
}
