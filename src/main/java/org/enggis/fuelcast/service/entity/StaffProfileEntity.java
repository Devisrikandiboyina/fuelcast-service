package org.enggis.fuelcast.service.entity;

import jakarta.persistence.*;
import lombok.*;
import lombok.experimental.SuperBuilder;
import org.enggis.fuelcast.service.enums.ShiftType;
import org.hibernate.annotations.UuidGenerator;

import java.time.LocalDate;
import java.util.UUID;

@EqualsAndHashCode(callSuper = true)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@SuperBuilder
@Entity
@Table(name = "staff_profiles", indexes = {
        @Index(name = "idx_staff_retailer", columnList = "retailer_id"),
        @Index(name = "idx_staff_station", columnList = "station_id"),
        @Index(name = "idx_staff_user", columnList = "user_id")
}, uniqueConstraints = {
        @UniqueConstraint(name = "uk_staff_emp_code_tenant", columnNames = {"employee_code", "tenant_id"})
})
public class StaffProfileEntity extends BaseEntity {

    @Id
    @GeneratedValue
    @UuidGenerator
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @OneToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", nullable = false, unique = true)
    private UserEntity user;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "retailer_id", nullable = false)
    private RetailerEntity retailer;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "station_id", nullable = false)
    private StationEntity station;

    @Column(name = "employee_code", nullable = false, length = 60)
    private String employeeCode;

    @Column(name = "designation", length = 100)
    @Builder.Default
    private String designation = "Pump Attendant";

    @Enumerated(EnumType.STRING)
    @Column(name = "preferred_shift_type", length = 30)
    @Builder.Default
    private ShiftType preferredShiftType = ShiftType.MORNING;

    @Column(name = "emergency_contact", length = 50)
    private String emergencyContact;

    @Column(name = "joining_date")
    private LocalDate joiningDate;

    @Column(name = "is_bunk_manager", nullable = false)
    @Builder.Default
    private boolean isBunkManager = false;

    @Column(name = "is_active", nullable = false)
    @Builder.Default
    private boolean isActive = true;
}

