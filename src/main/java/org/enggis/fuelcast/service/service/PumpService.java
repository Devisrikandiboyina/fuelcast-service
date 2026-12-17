package org.enggis.fuelcast.service.service;

import lombok.RequiredArgsConstructor;
import org.enggis.fuelcast.service.dto.request.UpdatePumpRequest;
import org.enggis.fuelcast.service.dto.response.PumpResponse;
import org.enggis.fuelcast.service.entity.DispensingPointEntity;
import org.enggis.fuelcast.service.entity.PumpEntity;
import org.enggis.fuelcast.service.entity.StationEntity;
import org.enggis.fuelcast.service.exception.BusinessValidationException;
import org.enggis.fuelcast.service.exception.ResourceNotFoundException;
import org.enggis.fuelcast.service.repository.DispensingPointRepository;
import org.enggis.fuelcast.service.repository.PumpRepository;
import org.enggis.fuelcast.service.service.impl.RetailerScopeHelper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

/** Pumps are created from the dispensing unit name the owner gives a nozzle, so there is one place to maintain them. */
@Service
@RequiredArgsConstructor
public class PumpService {

    private final PumpRepository pumpRepository;
    private final DispensingPointRepository dispensingPointRepository;
    private final RetailerScopeHelper retailerScopeHelper;

    /** Links the nozzle to the pump named by its dispensing unit, creating the pump on first use. */
    @Transactional
    public void linkPump(DispensingPointEntity point) {
        String name = point.getDispensingUnitName();
        point.setPump(name == null || name.isBlank() ? null : findOrCreate(point.getStation(), name.trim()));
    }

    @Transactional
    public void linkExistingNozzles() {
        List<DispensingPointEntity> points = dispensingPointRepository.findAllByPumpIsNullAndDispensingUnitNameIsNotNull();
        points.forEach(this::linkPump);
        dispensingPointRepository.saveAll(points);
    }

    @Transactional(readOnly = true)
    public List<PumpResponse> getPumps(UUID stationId) {
        StationEntity station = retailerScopeHelper.resolveAccessibleStation(stationId, null);
        return pumpRepository.findAllByStationIdAndIsDeletedFalseOrderByPumpName(station.getId()).stream()
                .map(PumpService::toResponse).toList();
    }

    @Transactional
    public PumpResponse updatePump(UUID stationId, UUID pumpId, UpdatePumpRequest request) {
        StationEntity station = retailerScopeHelper.resolveAccessibleStation(stationId, null);
        PumpEntity pump = pumpRepository.findByIdAndStationIdAndIsDeletedFalse(pumpId, station.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Pump not found with id: " + pumpId));
        String name = request.getPumpName().trim();
        pumpRepository.findByStationIdAndPumpNameIgnoreCaseAndIsDeletedFalse(station.getId(), name)
                .filter(other -> !other.getId().equals(pump.getId()))
                .ifPresent(other -> {
                    throw new BusinessValidationException("This station already has a pump named " + name);
                });
        pump.setPumpName(name);
        pump.setManufacturer(request.getManufacturer());
        pump.setActive(request.getIsActive());
        List<DispensingPointEntity> nozzles = dispensingPointRepository.findAllByPumpId(pump.getId());
        nozzles.forEach(n -> n.setDispensingUnitName(name));
        dispensingPointRepository.saveAll(nozzles);
        return toResponse(pumpRepository.save(pump));
    }

    private PumpEntity findOrCreate(StationEntity station, String name) {
        return pumpRepository.findByStationIdAndPumpNameIgnoreCaseAndIsDeletedFalse(station.getId(), name)
                .orElseGet(() -> {
                    String digits = name.replaceAll("\\D", "");
                    int number = digits.isEmpty() || digits.length() > 4
                            ? pumpRepository.findAllByStationIdAndIsDeletedFalseOrderByPumpName(station.getId()).size() + 1
                            : Integer.parseInt(digits);
                    return pumpRepository.save(PumpEntity.builder()
                            .station(station).pumpName(name).pumpCode("P%03d".formatted(number)).isActive(true)
                            .tenantId(station.getTenantId()).build());
                });
    }

    private static PumpResponse toResponse(PumpEntity p) {
        return new PumpResponse(p.getId(), p.getPumpCode(), p.getPumpName(), p.getManufacturer(), p.isActive());
    }
}
