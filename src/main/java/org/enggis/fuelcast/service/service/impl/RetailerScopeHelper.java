package org.enggis.fuelcast.service.service.impl;

import lombok.RequiredArgsConstructor;
import org.enggis.fuelcast.service.constants.ErrorMessages;
import org.enggis.fuelcast.service.context.SecurityContextUtils;
import org.enggis.fuelcast.service.entity.RetailerEntity;
import org.enggis.fuelcast.service.entity.StationEntity;
import org.enggis.fuelcast.service.exception.ResourceNotFoundException;
import org.enggis.fuelcast.service.exception.UnauthorizedAccessException;
import org.enggis.fuelcast.service.repository.RetailerRepository;
import org.enggis.fuelcast.service.repository.StationRepository;
import org.springframework.stereotype.Component;

import java.util.UUID;

@Component
@RequiredArgsConstructor
public class RetailerScopeHelper {

    private final RetailerRepository retailerRepository;
    private final StationRepository stationRepository;

    public RetailerEntity resolveRetailer(UUID requestedRetailerId) {
        String tenantId = SecurityContextUtils.getTenantId();
        if (SecurityContextUtils.isAdmin()) {
            if (requestedRetailerId != null) {
                return retailerRepository.findByIdAndTenantIdAndIsDeletedFalse(requestedRetailerId, tenantId)
                        .orElseThrow(() -> new ResourceNotFoundException("Retailer not found with id: " + requestedRetailerId));
            }
            return retailerRepository.findAllByTenantIdAndIsDeletedFalse(tenantId).stream()
                    .findFirst()
                    .orElseThrow(() -> new ResourceNotFoundException("No retailer configured for tenant"));
        }

        if (SecurityContextUtils.isRetailer() || SecurityContextUtils.isStaff()) {
            UUID ownedRetailerId = SecurityContextUtils.getRetailerId();
            if (ownedRetailerId == null && SecurityContextUtils.isRetailer()) {
                return retailerRepository.findByOwnerUserIdAndTenantIdAndIsDeletedFalse(
                                SecurityContextUtils.getUserId(), tenantId)
                        .orElseThrow(() -> new UnauthorizedAccessException(ErrorMessages.ACCESS_DENIED_OWNERSHIP));
            }
            if (ownedRetailerId == null) {
                throw new UnauthorizedAccessException(ErrorMessages.ACCESS_DENIED_OWNERSHIP);
            }
            if (requestedRetailerId != null && !requestedRetailerId.equals(ownedRetailerId)) {
                throw new UnauthorizedAccessException(ErrorMessages.ACCESS_DENIED_OWNERSHIP);
            }
            return retailerRepository.findByIdAndTenantIdAndIsDeletedFalse(ownedRetailerId, tenantId)
                    .orElseThrow(() -> new ResourceNotFoundException("Retailer not found with id: " + ownedRetailerId));
        }

        throw new UnauthorizedAccessException(ErrorMessages.ACCESS_DENIED_OWNERSHIP);
    }

    public StationEntity resolveAccessibleStation(UUID stationId, UUID requestedRetailerId) {
        String tenantId = SecurityContextUtils.getTenantId();
        StationEntity station = stationRepository.findByIdAndTenantIdAndIsDeletedFalse(stationId, tenantId)
                .orElseThrow(() -> new ResourceNotFoundException("Station not found with id: " + stationId));

        if (SecurityContextUtils.isAdmin()) {
            return station;
        }
        if (SecurityContextUtils.isDistributor()) {
            UUID distId = SecurityContextUtils.getDistributorId();
            if (distId != null && station.getDistributor().getId().equals(distId)) {
                return station;
            }
            throw new UnauthorizedAccessException(ErrorMessages.ACCESS_DENIED_OWNERSHIP);
        }
        if (SecurityContextUtils.isRetailer()) {
            RetailerEntity retailer = resolveRetailer(requestedRetailerId);
            if (!station.getRetailer().getId().equals(retailer.getId())) {
                throw new UnauthorizedAccessException(ErrorMessages.ACCESS_DENIED_OWNERSHIP);
            }
            return station;
        }
        if (SecurityContextUtils.isStaff()) {
            UUID assignedStationId = SecurityContextUtils.getAssignedStationId();
            if (assignedStationId == null || !station.getId().equals(assignedStationId)) {
                throw new UnauthorizedAccessException(ErrorMessages.ACCESS_DENIED_OWNERSHIP);
            }
            return station;
        }
        throw new UnauthorizedAccessException(ErrorMessages.ACCESS_DENIED_OWNERSHIP);
    }
}

