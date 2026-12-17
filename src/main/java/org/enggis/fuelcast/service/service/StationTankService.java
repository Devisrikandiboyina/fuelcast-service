package org.enggis.fuelcast.service.service;

import org.enggis.fuelcast.service.dto.request.*;
import org.enggis.fuelcast.service.dto.response.FuelTankResponse;
import org.enggis.fuelcast.service.dto.response.StationResponse;
import org.enggis.fuelcast.service.dto.response.TankSensorReadingResponse;
import org.enggis.fuelcast.service.enums.TankRiskStatus;

import java.util.List;
import java.util.UUID;

public interface StationTankService {
    List<StationResponse> getStations(UUID distributorId, String city, TankRiskStatus riskStatus, String search);
    StationResponse getStationById(UUID distributorId, UUID stationId);
    StationResponse createStation(UUID distributorId, CreateStationRequest request);
    FuelTankResponse addTankToStation(UUID distributorId, UUID stationId, CreateTankRequest request);
    FuelTankResponse updateTankDip(UUID distributorId, UUID tankId, UpdateTankDipRequest request);
    FuelTankResponse configureTankNozzles(UUID distributorId, UUID tankId, ConfigureTankNozzlesRequest request);
    TankSensorReadingResponse recordSensorReading(UUID distributorId, UUID tankId, SensorReadingRequest request);
    List<TankSensorReadingResponse> getSensorHistory(UUID distributorId, UUID tankId);
}
