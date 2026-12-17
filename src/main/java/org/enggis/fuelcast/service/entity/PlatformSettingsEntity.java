package org.enggis.fuelcast.service.entity;

import jakarta.persistence.*;
import lombok.*;
import lombok.experimental.SuperBuilder;
import org.hibernate.annotations.UuidGenerator;

import java.time.LocalTime;
import java.util.UUID;

@EqualsAndHashCode(callSuper = true)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@SuperBuilder
@Entity
@Table(name = "platform_settings")
public class PlatformSettingsEntity extends BaseEntity {

    @Id
    @GeneratedValue
    @UuidGenerator
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @Column(name = "morning_opening_time", nullable = false)
    @Builder.Default
    private LocalTime morningOpeningTime = LocalTime.of(6, 0);

    @Column(name = "evening_closing_time", nullable = false)
    @Builder.Default
    private LocalTime eveningClosingTime = LocalTime.of(22, 0);

    @Column(name = "critical_red_days", nullable = false)
    @Builder.Default
    private double criticalRedDays = 1.0;

    @Column(name = "warning_amber_days", nullable = false)
    @Builder.Default
    private double warningAmberDays = 3.0;

    @Column(name = "mandatory_2fa", nullable = false)
    @Builder.Default
    private boolean mandatory2fa = true;

    @Column(name = "new_device_alerts", nullable = false)
    @Builder.Default
    private boolean newDeviceAlerts = true;

    @Column(name = "auto_session_timeout_minutes", nullable = false)
    @Builder.Default
    private int autoSessionTimeoutMinutes = 30;
}

