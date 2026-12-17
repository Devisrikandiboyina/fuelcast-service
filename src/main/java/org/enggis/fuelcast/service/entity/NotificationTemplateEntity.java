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
@Table(name = "notification_templates")
public class NotificationTemplateEntity extends BaseEntity {

    @Id
    @GeneratedValue
    @UuidGenerator
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @Column(name = "template_type", nullable = false, length = 100)
    private String templateType;

    @Column(name = "language", nullable = false, length = 20)
    @Builder.Default
    private String language = "EN";

    @Column(name = "title", length = 180)
    private String title;

    @Column(name = "message_body", nullable = false, length = 1500)
    private String messageBody;

    @Column(name = "is_active", nullable = false)
    @Builder.Default
    private boolean isActive = true;
}

