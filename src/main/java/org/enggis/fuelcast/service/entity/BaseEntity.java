package org.enggis.fuelcast.service.entity;

import jakarta.persistence.Column;
import jakarta.persistence.EntityListeners;
import jakarta.persistence.MappedSuperclass;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.experimental.SuperBuilder;
import org.springframework.data.annotation.CreatedBy;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.annotation.LastModifiedBy;
import org.springframework.data.annotation.LastModifiedDate;
import org.springframework.data.jpa.domain.support.AuditingEntityListener;

import java.io.Serializable;
import java.time.Instant;

@NoArgsConstructor
@MappedSuperclass
@EntityListeners(AuditingEntityListener.class)
@Setter
@Getter
@SuperBuilder(toBuilder = true)
public abstract class BaseEntity implements Serializable {

    @CreatedDate
    private Instant createdAt;

    @Column(name = "tenant_id", length = 100)
    private String tenantId;

    @LastModifiedDate
    private Instant updatedAt;

    private Instant deletedAt;

    @CreatedBy
    private String createdBy;

    @LastModifiedBy
    private String updatedBy;

    private String createdByUUID;

    private String updatedByUUID;

    private String deletedBy;

    private boolean isDeleted;
}

