package org.enggis.fuelcast.service.service.impl;

import lombok.RequiredArgsConstructor;
import org.enggis.fuelcast.service.constants.AppConstants;
import org.enggis.fuelcast.service.dto.request.OnboardRetailerRequest;
import org.enggis.fuelcast.service.dto.response.RefillOrderResponse;
import org.enggis.fuelcast.service.dto.response.RetailerManagementResponse;
import org.enggis.fuelcast.service.dto.response.RetailerResponse;
import org.enggis.fuelcast.service.entity.*;
import org.enggis.fuelcast.service.enums.SubscriptionPlan;
import org.enggis.fuelcast.service.exception.BusinessValidationException;
import org.enggis.fuelcast.service.exception.ResourceNotFoundException;
import org.enggis.fuelcast.service.repository.*;
import org.enggis.fuelcast.service.service.DistributorRetailerService;
import org.enggis.fuelcast.service.utils.PasswordUtils;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class DistributorRetailerServiceImpl implements DistributorRetailerService {

    private final DistributorScopeHelper scopeHelper;
    private final RetailerRepository retailerRepository;
    private final StationRepository stationRepository;
    private final RefillOrderRepository refillOrderRepository;
    private final RefillOrderServiceImpl refillOrderService;
    private final RoleRepository roleRepository;
    private final UserRepository userRepository;
    private final UserAuthRepository userAuthRepository;
    private final PasswordEncoder passwordEncoder;

    @Override
    @Transactional(readOnly = true)
    public RetailerManagementResponse getRetailers(UUID distributorId, String search) {
        DistributorEntity distributor = scopeHelper.resolveDistributor(distributorId);
        String tenantId = distributor.getTenantId();

        List<RetailerEntity> all = retailerRepository
                .findAllByDistributorIdAndTenantIdAndIsDeletedFalse(distributor.getId(), tenantId);

        long totalStations = stationRepository.countByDistributorIdAndTenantIdAndIsDeletedFalse(distributor.getId(), tenantId);
        long freeCount = all.stream().filter(r -> r.getSubscriptionPlan() == SubscriptionPlan.FREE).count();
        long goldCount = all.stream().filter(r -> r.getSubscriptionPlan() == SubscriptionPlan.GOLD).count();
        long platCount = all.stream().filter(r -> r.getSubscriptionPlan() == SubscriptionPlan.PLATINUM).count();
        BigDecimal totalCredit = all.stream()
                .map(r -> r.getCreditLimit() != null ? r.getCreditLimit() : BigDecimal.ZERO)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        List<RetailerResponse> filtered = all.stream()
                .filter(r -> search == null || search.isBlank()
                        || r.getOwnerName().toLowerCase().contains(search.trim().toLowerCase())
                        || r.getBusinessName().toLowerCase().contains(search.trim().toLowerCase())
                        || r.getEmail().toLowerCase().contains(search.trim().toLowerCase()))
                .map(r -> toResponse(r, tenantId))
                .toList();

        return RetailerManagementResponse.builder()
                .totalClients(all.size())
                .retailPumpsConnected(totalStations)
                .freePlanCount(freeCount)
                .goldPlanCount(goldCount)
                .platinumPlanCount(platCount)
                .totalCreditLimit(totalCredit)
                .retailers(filtered)
                .build();
    }

    @Override
    @Transactional
    public RetailerResponse onboardRetailer(UUID distributorId, OnboardRetailerRequest request) {
        DistributorEntity distributor = scopeHelper.resolveDistributor(distributorId);
        String tenantId = distributor.getTenantId();
        String email = request.getEmail().trim().toLowerCase();

        if (userRepository.existsByEmailIgnoreCaseAndTenantIdAndIsDeletedFalse(email, tenantId)) {
            throw new BusinessValidationException("A user account already exists with email: " + email);
        }

        SubscriptionPlan plan = request.getSubscriptionPlan() != null ? request.getSubscriptionPlan() : SubscriptionPlan.FREE;
        int defaultMaxStations = switch (plan) {
            case FREE -> 3;
            case GOLD -> 10;
            case PLATINUM -> 25;
        };

        RetailerEntity retailer = retailerRepository.save(RetailerEntity.builder()
                .distributor(distributor)
                .ownerName(request.getOwnerName().trim())
                .businessName(request.getBusinessName().trim())
                .phoneNumber(request.getPhoneNumber())
                .email(email)
                .region(request.getRegion())
                .depotName(request.getDepotName())
                .subscriptionPlan(plan)
                .maxStationsAllowed(request.getMaxStationsAllowed() != null ? request.getMaxStationsAllowed() : defaultMaxStations)
                .creditLimit(request.getCreditLimit() != null ? request.getCreditLimit() : BigDecimal.ZERO)
                .creditStatus(request.getCreditStatus() != null ? request.getCreditStatus() : "ACTIVE_CREDIT")
                .isActive(true)
                .tenantId(tenantId)
                .build());

        RoleEntity retailerRole = roleRepository
                .findByNameIgnoreCaseAndTenantIdAndIsDeletedFalse(AppConstants.ROLE_RETAILER, tenantId)
                .orElseThrow(() -> new ResourceNotFoundException("RETAILER role is not initialized"));

        String[] nameParts = request.getOwnerName().trim().split("\\s+", 2);
        UserEntity user = userRepository.save(UserEntity.builder()
                .firstName(nameParts[0])
                .lastName(nameParts.length > 1 ? nameParts[1] : "")
                .phoneNumber(request.getPhoneNumber())
                .email(email)
                .role(retailerRole)
                .distributorId(distributor.getId())
                .retailerId(retailer.getId())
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
                .roleEntity(retailerRole)
                .isActivated(true)
                .isActive(true)
                .tenantId(tenantId)
                .build());

        retailer.setOwnerUserId(user.getId());
        retailerRepository.save(retailer);

        return toResponse(retailer, tenantId);
    }

    @Override
    @Transactional
    public RetailerResponse updateRetailer(UUID distributorId, UUID retailerId, OnboardRetailerRequest request) {
        DistributorEntity distributor = scopeHelper.resolveDistributor(distributorId);
        String tenantId = distributor.getTenantId();
        RetailerEntity retailer = retailerRepository
                .findByIdAndDistributorIdAndTenantIdAndIsDeletedFalse(retailerId, distributor.getId(), tenantId)
                .orElseThrow(() -> new ResourceNotFoundException("Retailer not found with id: " + retailerId));

        if (request.getOwnerName() != null) retailer.setOwnerName(request.getOwnerName().trim());
        if (request.getBusinessName() != null) retailer.setBusinessName(request.getBusinessName().trim());
        if (request.getPhoneNumber() != null) retailer.setPhoneNumber(request.getPhoneNumber());
        if (request.getRegion() != null) retailer.setRegion(request.getRegion());
        if (request.getDepotName() != null) retailer.setDepotName(request.getDepotName());
        if (request.getSubscriptionPlan() != null) retailer.setSubscriptionPlan(request.getSubscriptionPlan());
        if (request.getMaxStationsAllowed() != null) retailer.setMaxStationsAllowed(request.getMaxStationsAllowed());
        if (request.getCreditLimit() != null) retailer.setCreditLimit(request.getCreditLimit());
        if (request.getCreditStatus() != null) retailer.setCreditStatus(request.getCreditStatus());

        return toResponse(retailerRepository.save(retailer), tenantId);
    }

    @Override
    @Transactional(readOnly = true)
    public List<RefillOrderResponse> getRetailerRefills(UUID distributorId, UUID retailerId) {
        DistributorEntity distributor = scopeHelper.resolveDistributor(distributorId);
        String tenantId = distributor.getTenantId();
        retailerRepository.findByIdAndDistributorIdAndTenantIdAndIsDeletedFalse(retailerId, distributor.getId(), tenantId)
                .orElseThrow(() -> new ResourceNotFoundException("Retailer not found with id: " + retailerId));

        return refillOrderRepository
                .findAllByRetailerIdAndTenantIdAndIsDeletedFalseOrderByCreatedAtDesc(retailerId, tenantId)
                .stream()
                .map(refillOrderService::toResponse)
                .toList();
    }

    private RetailerResponse toResponse(RetailerEntity r, String tenantId) {
        long activeStations = stationRepository.countByRetailerIdAndTenantIdAndIsDeletedFalse(r.getId(), tenantId);
        return RetailerResponse.builder()
                .id(r.getId())
                .distributorId(r.getDistributor().getId())
                .ownerName(r.getOwnerName())
                .businessName(r.getBusinessName())
                .phoneNumber(r.getPhoneNumber())
                .email(r.getEmail())
                .region(r.getRegion())
                .depotName(r.getDepotName())
                .subscriptionPlan(r.getSubscriptionPlan())
                .activeStationsCount(activeStations)
                .maxStationsAllowed(r.getMaxStationsAllowed())
                .creditLimit(r.getCreditLimit())
                .creditStatus(r.getCreditStatus())
                .ownerUserId(r.getOwnerUserId())
                .isActive(r.isActive())
                .build();
    }
}

