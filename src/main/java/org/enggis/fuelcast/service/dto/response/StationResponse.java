package org.enggis.fuelcast.service.dto.response;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.enggis.fuelcast.service.enums.TankRiskStatus;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class StationResponse {
    private UUID id;
    private UUID distributorId;
    private UUID retailerId;
    private String retailerName;
    private String retailerPhone;
    private String name;
    private String stationCode;
    private String address;
    private String city;
    private String state;
    private Double latitude;
    private Double longitude;
    private String depotName;
    private int deliveryLeadDays;
    private String officialEmail;
    private String pesoLicenseNumber;
    private String syncMode;
    private String connectionStatus;
    private String failureCategory;
    private java.time.Instant lastPingAt;
    private boolean telemetryActive;
    private boolean isActive;
    private BigDecimal totalCapacityLiters;
    private TankRiskStatus overallRiskStatus;
    private double minDaysLeft;
    private List<FuelTankResponse> tanks;
}

