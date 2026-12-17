package org.enggis.fuelcast.service.service.impl;

import lombok.RequiredArgsConstructor;
import org.enggis.fuelcast.service.dto.request.TankerRequest;
import org.enggis.fuelcast.service.dto.response.TankerFleetResponse;
import org.enggis.fuelcast.service.dto.response.TankerResponse;
import org.enggis.fuelcast.service.entity.DistributorEntity;
import org.enggis.fuelcast.service.entity.TankerEntity;
import org.enggis.fuelcast.service.enums.TankerStatus;
import org.enggis.fuelcast.service.exception.BusinessValidationException;
import org.enggis.fuelcast.service.exception.ResourceNotFoundException;
import org.enggis.fuelcast.service.repository.TankerRepository;
import org.enggis.fuelcast.service.service.TankerService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class TankerServiceImpl implements TankerService {

    private final DistributorScopeHelper scopeHelper;
    private final TankerRepository tankerRepository;

    @Override
    @Transactional(readOnly = true)
    public TankerFleetResponse getFleet(UUID distributorId, TankerStatus status, String search) {
        DistributorEntity distributor = scopeHelper.resolveDistributor(distributorId);
        List<TankerEntity> allTankers = tankerRepository
                .findAllByDistributorIdAndTenantIdAndIsDeletedFalse(distributor.getId(), distributor.getTenantId());

        int available = 0;
        int inTransit = 0;
        int loading = 0;
        int drivers = 0;
        long payload = 0;

        for (TankerEntity t : allTankers) {
            payload += t.getTotalCapacityLiters();
            if (t.getAssignedDriverName() != null && !t.getAssignedDriverName().isBlank()) {
                drivers++;
            }
            if (t.getStatus() == TankerStatus.AVAILABLE) available++;
            else if (t.getStatus() == TankerStatus.ON_THE_WAY) inTransit++;
            else if (t.getStatus() == TankerStatus.LOADING_IN_DEPOT) loading++;
        }

        List<TankerResponse> filtered = allTankers.stream()
                .filter(t -> status == null || t.getStatus() == status)
                .filter(t -> search == null || search.isBlank()
                        || t.getRegistrationNumber().toLowerCase().contains(search.trim().toLowerCase())
                        || (t.getAssignedDriverName() != null && t.getAssignedDriverName().toLowerCase().contains(search.trim().toLowerCase())))
                .map(this::toResponse)
                .toList();

        return TankerFleetResponse.builder()
                .totalFleet(allTankers.size())
                .availableStandby(available)
                .inTransit(inTransit)
                .depotLoading(loading)
                .driversOnDuty(drivers)
                .activeFleetPayloadLiters(payload)
                .tankers(filtered)
                .build();
    }

    @Override
    @Transactional
    public TankerResponse addTanker(UUID distributorId, TankerRequest request) {
        DistributorEntity distributor = scopeHelper.resolveDistributor(distributorId);
        String reg = request.getRegistrationNumber().trim().toUpperCase();
        if (tankerRepository.existsByRegistrationNumberIgnoreCaseAndTenantIdAndIsDeletedFalse(reg, distributor.getTenantId())) {
            throw new BusinessValidationException("Tanker already exists with registration: " + reg);
        }

        TankerEntity tanker = tankerRepository.save(TankerEntity.builder()
                .distributor(distributor)
                .registrationNumber(reg)
                .totalCapacityLiters(request.getTotalCapacityLiters())
                .compartmentsLiters(request.getCompartmentsLiters())
                .assignedDriverName(request.getAssignedDriverName())
                .assignedDriverPhone(request.getAssignedDriverPhone())
                .status(request.getStatus() != null ? request.getStatus() : TankerStatus.AVAILABLE)
                .currentMission(request.getCurrentMission())
                .isActive(true)
                .tenantId(distributor.getTenantId())
                .build());
        return toResponse(tanker);
    }

    @Override
    @Transactional
    public TankerResponse updateTanker(UUID distributorId, UUID tankerId, TankerRequest request) {
        DistributorEntity distributor = scopeHelper.resolveDistributor(distributorId);
        TankerEntity tanker = tankerRepository
                .findByIdAndDistributorIdAndTenantIdAndIsDeletedFalse(tankerId, distributor.getId(), distributor.getTenantId())
                .orElseThrow(() -> new ResourceNotFoundException("Tanker not found with id: " + tankerId));

        if (request.getTotalCapacityLiters() > 0) tanker.setTotalCapacityLiters(request.getTotalCapacityLiters());
        if (request.getCompartmentsLiters() != null) tanker.setCompartmentsLiters(request.getCompartmentsLiters());
        if (request.getAssignedDriverName() != null) tanker.setAssignedDriverName(request.getAssignedDriverName());
        if (request.getAssignedDriverPhone() != null) tanker.setAssignedDriverPhone(request.getAssignedDriverPhone());
        if (request.getStatus() != null) tanker.setStatus(request.getStatus());
        if (request.getCurrentMission() != null) tanker.setCurrentMission(request.getCurrentMission());

        return toResponse(tankerRepository.save(tanker));
    }

    @Override
    @Transactional
    public TankerResponse updateTankerStatus(UUID distributorId, UUID tankerId, TankerStatus status, String currentMission) {
        DistributorEntity distributor = scopeHelper.resolveDistributor(distributorId);
        TankerEntity tanker = tankerRepository
                .findByIdAndDistributorIdAndTenantIdAndIsDeletedFalse(tankerId, distributor.getId(), distributor.getTenantId())
                .orElseThrow(() -> new ResourceNotFoundException("Tanker not found with id: " + tankerId));
        tanker.setStatus(status);
        if (currentMission != null) {
            tanker.setCurrentMission(currentMission);
        }
        return toResponse(tankerRepository.save(tanker));
    }

    private TankerResponse toResponse(TankerEntity t) {
        return TankerResponse.builder()
                .id(t.getId())
                .distributorId(t.getDistributor().getId())
                .registrationNumber(t.getRegistrationNumber())
                .totalCapacityLiters(t.getTotalCapacityLiters())
                .compartmentsLiters(t.getCompartmentsLiters())
                .assignedDriverName(t.getAssignedDriverName())
                .assignedDriverPhone(t.getAssignedDriverPhone())
                .status(t.getStatus())
                .currentMission(t.getCurrentMission())
                .isActive(t.isActive())
                .build();
    }
}

