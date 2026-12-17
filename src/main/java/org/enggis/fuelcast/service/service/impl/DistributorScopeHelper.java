package org.enggis.fuelcast.service.service.impl;

import lombok.RequiredArgsConstructor;
import org.enggis.fuelcast.service.constants.ErrorMessages;
import org.enggis.fuelcast.service.context.SecurityContextUtils;
import org.enggis.fuelcast.service.entity.DistributorEntity;
import org.enggis.fuelcast.service.exception.ResourceNotFoundException;
import org.enggis.fuelcast.service.exception.UnauthorizedAccessException;
import org.enggis.fuelcast.service.repository.DistributorRepository;
import org.springframework.stereotype.Component;

import java.util.UUID;

@Component
@RequiredArgsConstructor
public class DistributorScopeHelper {

    private final DistributorRepository distributorRepository;

    public DistributorEntity resolveDistributor(UUID requestedDistributorId) {
        String tenantId = SecurityContextUtils.getTenantId();
        UUID targetDistributorId = requestedDistributorId;

        if (SecurityContextUtils.isDistributor()) {
            UUID ownedDistributorId = SecurityContextUtils.getDistributorId();
            if (ownedDistributorId == null) {
                return distributorRepository.findByOwnerUserIdAndTenantIdAndIsDeletedFalse(
                                SecurityContextUtils.getUserId(), tenantId)
                        .orElseThrow(() -> new UnauthorizedAccessException(ErrorMessages.ACCESS_DENIED_OWNERSHIP));
            }
            if (targetDistributorId != null && !targetDistributorId.equals(ownedDistributorId)) {
                throw new UnauthorizedAccessException(ErrorMessages.ACCESS_DENIED_OWNERSHIP);
            }
            targetDistributorId = ownedDistributorId;
        } else if (!SecurityContextUtils.isAdmin()) {
            throw new UnauthorizedAccessException(ErrorMessages.ACCESS_DENIED_OWNERSHIP);
        }

        if (targetDistributorId == null) {
            return distributorRepository.findAllByTenantIdAndIsDeletedFalse(tenantId).stream()
                    .findFirst()
                    .orElseThrow(() -> new ResourceNotFoundException("No distributor configured for tenant"));
        }

        UUID resolvedId = targetDistributorId;
        return distributorRepository.findByIdAndTenantIdAndIsDeletedFalse(resolvedId, tenantId)
                .orElseThrow(() -> new ResourceNotFoundException("Distributor not found with id: " + resolvedId));
    }
}

