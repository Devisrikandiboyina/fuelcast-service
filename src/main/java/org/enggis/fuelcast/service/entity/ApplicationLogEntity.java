package org.enggis.fuelcast.service.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.UuidGenerator;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "application_logs", indexes = {
        @Index(name = "idx_app_logs_tenant", columnList = "tenant_id"),
        @Index(name = "idx_app_logs_module", columnList = "module")
})
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ApplicationLogEntity {

    @Id
    @GeneratedValue
    @UuidGenerator
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @Column(name = "timestamp", nullable = false)
    private Instant timestamp;

    @Column(name = "tenant_id", length = 100)
    private String tenantId;

    @Column(name = "user_id")
    private UUID userId;

    @Column(name = "user_name", length = 150)
    private String userName;

    @Column(name = "module", length = 100)
    private String module;

    @Column(name = "operation", length = 50)
    private String operation;

    @Column(name = "entity_type", length = 100)
    private String entityType;

    @Column(name = "entity_id")
    private UUID entityId;

    @Column(name = "message", length = 512)
    private String message;

    @Column(name = "previous_value", columnDefinition = "LONGTEXT")
    private String previousValue;

    @Column(name = "latest_value", columnDefinition = "LONGTEXT")
    private String latestValue;

    @Column(name = "ip_address", length = 100)
    private String ipAddress;

    @Column(name = "user_agent", length = 512)
    private String userAgent;
}

