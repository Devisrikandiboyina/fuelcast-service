package org.enggis.fuelcast.service.service;

import lombok.RequiredArgsConstructor;
import org.enggis.fuelcast.service.context.SecurityContextUtils;
import org.enggis.fuelcast.service.dto.response.OcrExtractionResponse;
import org.enggis.fuelcast.service.entity.OcrExtractionEntity;
import org.enggis.fuelcast.service.exception.BusinessValidationException;
import org.enggis.fuelcast.service.exception.ResourceNotFoundException;
import org.enggis.fuelcast.service.repository.OcrExtractionRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.RoundingMode;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Duration;
import java.time.Instant;
import java.util.HexFormat;
import java.util.UUID;

/**
 * Reads meter photos and remembers what was read, so a reading is saved with the value the server saw and not with a
 * number sent by the browser.
 */
@Service
@RequiredArgsConstructor
public class OcrService {

    private static final int LOW_CONFIDENCE = 80;
    private static final Duration VALID_FOR = Duration.ofMinutes(30);

    private final OcrClient ocrClient;
    private final FileStorageService fileStorage;
    private final OcrExtractionRepository extractionRepository;

    @Value("${fuelcast.app.ocr.enforced:true}")
    private boolean enforced;

    /** Not transactional: the OCR call must not hold a database connection. */
    public OcrExtractionResponse extract(String imageUrl) {
        byte[] image = fileStorage.readByUrl(imageUrl);
        String hash = sha256(image);
        String tenantId = SecurityContextUtils.getTenantId();
        if (extractionRepository.existsByImageSha256AndTenantIdAndUsedAtIsNotNull(hash, tenantId)) {
            throw new BusinessValidationException("This photo was already used for another reading. Take a new photo");
        }
        OcrClient.Result result = ocrClient.extract(image);
        String rawText = result.rawText().length() > 1000 ? result.rawText().substring(0, 1000) : result.rawText();
        OcrExtractionEntity saved = extractionRepository.save(OcrExtractionEntity.builder()
                .imageUrl(imageUrl)
                .imageSha256(hash)
                .detectedValue(result.value() != null ? result.value().setScale(2, RoundingMode.HALF_UP) : null)
                .confidence(result.confidence())
                .rawText(rawText)
                .requestedByUserId(SecurityContextUtils.getUserId())
                .tenantId(tenantId)
                .build());
        return new OcrExtractionResponse(saved.getId(), saved.getDetectedValue(), saved.getConfidence(),
                saved.getConfidence() < LOW_CONFIDENCE, rawText, imageUrl);
    }

    /** Takes a photo's value for a reading. Each photo counts once, and only for the person who took it. */
    @Transactional
    public OcrExtractionEntity use(UUID extractionId) {
        OcrExtractionEntity extraction = extractionRepository
                .findByIdForUpdate(extractionId, SecurityContextUtils.getTenantId())
                .filter(e -> e.getRequestedByUserId().equals(SecurityContextUtils.getUserId()))
                .orElseThrow(() -> new ResourceNotFoundException("Meter photo not found"));
        if (extraction.getUsedAt() != null) {
            throw new BusinessValidationException("This photo was already used for another reading. Take a new photo");
        }
        if (extraction.getDetectedValue() == null) {
            throw new BusinessValidationException("No meter value was found in this photo. Take a clearer photo");
        }
        if (extraction.getCreatedAt().plus(VALID_FOR).isBefore(Instant.now())) {
            throw new BusinessValidationException("This photo is too old. Take a new photo of the meter");
        }
        extraction.setUsedAt(Instant.now());
        return extractionRepository.save(extraction);
    }

    /** Staff must go through photo extraction; a value typed into the request is refused. */
    public void rejectTypedValueFromStaff() {
        if (enforced && SecurityContextUtils.isStaff()) {
            throw new BusinessValidationException("Capture a meter photo to submit this reading");
        }
    }

    private static String sha256(byte[] content) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(content));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }
}
