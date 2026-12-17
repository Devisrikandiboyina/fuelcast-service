package org.enggis.fuelcast.service.dto.request;

import lombok.Data;

@Data
public class UpdateStationProfileRequest {
    private String name;
    private String officialEmail;
    private String address;
    private String city;
    private String state;
    private Double latitude;
    private Double longitude;
    private String depotName;
    private Integer deliveryLeadDays;
    private String pesoLicenseNumber;
    private String syncMode;
}

