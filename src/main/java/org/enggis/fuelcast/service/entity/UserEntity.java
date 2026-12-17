package org.enggis.fuelcast.service.entity;

import jakarta.persistence.*;
import lombok.*;
import lombok.experimental.SuperBuilder;
import org.enggis.fuelcast.service.converter.ObjectJsonConverter;
import org.hibernate.annotations.UuidGenerator;

import java.util.UUID;

@EqualsAndHashCode(callSuper = true)
@Getter
@Setter
@ToString
@AllArgsConstructor
@NoArgsConstructor
@SuperBuilder
@Table(
        name = "users",
        indexes = {
                @Index(name = "idx_users_tenant_id", columnList = "tenant_id"),
                @Index(name = "idx_users_email", columnList = "email"),
                @Index(name = "idx_users_distributor_id", columnList = "distributor_id"),
                @Index(name = "idx_users_retailer_id", columnList = "retailer_id")
        },
        uniqueConstraints = {
                @UniqueConstraint(name = "uk_users_email_tenant", columnNames = {"email", "tenant_id"})
        }
)
@Entity
public class UserEntity extends BaseEntity {

    @Id
    @GeneratedValue
    @UuidGenerator
    @ToString.Exclude
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @Column(name = "first_name", length = 100)
    private String firstName;

    @Column(name = "last_name", length = 100)
    private String lastName;

    @Column(name = "phone_number", length = 50)
    private String phoneNumber;

    @Column(name = "email", nullable = false, length = 150)
    private String email;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "role_id", nullable = false)
    private RoleEntity role;

    @Column(name = "distributor_id")
    private UUID distributorId;

    @Column(name = "retailer_id")
    private UUID retailerId;

    @Column(name = "assigned_station_id")
    private UUID assignedStationId;

    @Column(name = "is_bunk_manager", nullable = false)
    @Builder.Default
    private boolean isBunkManager = false;

    @Column(name = "is_active", nullable = false)
    @Builder.Default
    private boolean isActive = true;

    @Column(name = "theme", columnDefinition = "LONGTEXT")
    @Convert(converter = ObjectJsonConverter.class)
    private Object theme;
}

