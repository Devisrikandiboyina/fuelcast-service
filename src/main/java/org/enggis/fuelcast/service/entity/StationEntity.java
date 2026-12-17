package org.enggis.fuelcast.service.entity;

import jakarta.persistence.*;
import lombok.*;
import lombok.experimental.SuperBuilder;
import org.hibernate.annotations.UuidGenerator;

import java.util.UUID;

@EqualsAndHashCode(callSuper = true)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@SuperBuilder
@Entity
@Table(name = "stations", indexes = {
        @Index(name = "idx_stations_distributor", columnList = "distributor_id"),
        @Index(name = "idx_stations_retailer", columnList = "retailer_id")
}, uniqueConstraints = {
        @UniqueConstraint(name = "uk_stations_code_tenant", columnNames = {"station_code", "tenant_id"})
})
public class StationEntity extends BaseEntity {

    @Id
    @GeneratedValue
    @UuidGenerator
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "distributor_id", nullable = false)
    private DistributorEntity distributor;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "retailer_id", nullable = false)
    private RetailerEntity retailer;

    @Column(name = "name", nullable = false, length = 180)
    private String name;

    @Column(name = "station_code", nullable = false, length = 60)
    private String stationCode;

    @Column(name = "address", length = 255)
    private String address;

    @Column(name = "city", length = 100)
    private String city;

    @Column(name = "state", length = 100)
    private String state;

    @Column(name = "latitude")
    private Double latitude;

    @Column(name = "longitude")
    private Double longitude;

    @Column(name = "depot_name", length = 150)
    private String depotName;

    @Column(name = "delivery_lead_days", nullable = false)
    @Builder.Default
    private int deliveryLeadDays = 2;

    @Column(name = "official_email", length = 150)
    private String officialEmail;

    @Column(name = "peso_license_number", length = 120)
    private String pesoLicenseNumber;

    @Column(name = "sync_mode", length = 60)
    @Builder.Default
    private String syncMode = "AUTO_SYNC";

    @Column(name = "connection_status", length = 30)
    @Builder.Default
    private String connectionStatus = "LIVE";

    @Column(name = "failure_category", length = 80)
    private String failureCategory;

    @Column(name = "last_ping_at")
    private java.time.Instant lastPingAt;

    @Column(name = "telemetry_active", nullable = false)
    @Builder.Default
    private boolean telemetryActive = true;

    @Column(name = "is_active", nullable = false)
    @Builder.Default
    private boolean isActive = true;

    @Column(name = "authorized_testing_liters", precision = 10, scale = 2)
    private java.math.BigDecimal authorizedTestingLiters;

    /** Off, or empty, until a real tank sensor sends readings. Tank levels then come from manual dips only. */
    @Column(name = "sensor_enabled")
    private Boolean sensorEnabled;

    @Column(name = "dip_variance_tolerance_liters", precision = 10, scale = 2)
    private java.math.BigDecimal dipVarianceToleranceLiters;
}
