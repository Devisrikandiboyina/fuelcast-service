package org.enggis.fuelcast.service.entity;

import jakarta.persistence.*;
import lombok.*;
import lombok.experimental.SuperBuilder;
import org.hibernate.annotations.UuidGenerator;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

/** Server-side record of what the OCR service read. A meter reading may only use each record once. */
@EqualsAndHashCode(callSuper = true)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@SuperBuilder
@Entity
@Table(name = "ocr_extractions", indexes = {
        @Index(name = "idx_ocr_image_hash", columnList = "image_sha256")
})
public class OcrExtractionEntity extends BaseEntity {

    @Id
    @GeneratedValue
    @UuidGenerator
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @Column(name = "image_url", nullable = false, length = 500)
    private String imageUrl;

    @Column(name = "image_sha256", nullable = false, length = 64)
    private String imageSha256;

    @Column(name = "detected_value", precision = 14, scale = 2)
    private BigDecimal detectedValue;

    @Column(name = "confidence", nullable = false)
    private int confidence;

    @Column(name = "raw_text", length = 1000)
    private String rawText;

    /** JSON list of the rows on the screen, kept only when the photo shows more than one reading to choose from. */
    @Column(name = "readings", length = 2000)
    private String readings;

    /** Position in {@link #readings} of the row the person chose. */
    @Column(name = "selected_reading")
    private Integer selectedReading;

    @Column(name = "requested_by_user_id", nullable = false)
    private UUID requestedByUserId;

    @Column(name = "used_at")
    private Instant usedAt;
}
