package org.enggis.fuelcast.service.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.util.List;
import java.util.UUID;

@Data
public class CreateStationRequest {

    @NotNull(message = "Retailer ID is required")
    private UUID retailerId;

    @NotBlank(message = "Station name is required")
    private String name;

    @NotBlank(message = "Station code is required")
    private String stationCode;

    private String address;
    private String city;
    private String state;
    private Double latitude;
    private Double longitude;
    private String depotName;
    private Integer deliveryLeadDays = 2;
    private String officialEmail;
    private String pesoLicenseNumber;
    private String syncMode = "IoT ATG Probes";
    private Boolean telemetryActive = true;
    private List<CreateTankRequest> tanks;
}

