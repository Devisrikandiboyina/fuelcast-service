package org.enggis.fuelcast.service.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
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
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

/**
 * Reads meter photos and remembers what was read, so a reading is saved with the value the server saw and not with a
 * number sent by the browser.
 */
@Service
@RequiredArgsConstructor
public class OcrService {

    private static final int LOW_CONFIDENCE = 80;
    private static final Duration VALID_FOR = Duration.ofMinutes(30);
    private static final int WHOLE_PHOTO = -1;

    private final OcrClient ocrClient;
    private final FileStorageService fileStorage;
    private final OcrExtractionRepository extractionRepository;
    private final ObjectMapper objectMapper;

    @Value("${fuelcast.app.ocr.enforced:true}")
    private boolean enforced;

    /** Not transactional: the OCR call must not hold a database connection. */
    public OcrExtractionResponse extract(String imageUrl) {
        byte[] image = fileStorage.readByUrl(imageUrl);
        String hash = sha256(image);
        String tenantId = SecurityContextUtils.getTenantId();
        Set<Integer> usedRows = usedRows(hash, tenantId);
        if (usedRows.contains(WHOLE_PHOTO)) {
            throw alreadyUsed();
        }
        OcrClient.Result result = ocrClient.extract(image);
        boolean mustChoose = result.value() == null && !result.readings().isEmpty();
        if (mustChoose ? usedRows.size() >= result.readings().size() : !usedRows.isEmpty()) {
            throw alreadyUsed();
        }
        String rawText = result.rawText().length() > 1000 ? result.rawText().substring(0, 1000) : result.rawText();
        OcrExtractionEntity saved = extractionRepository.save(OcrExtractionEntity.builder()
                .imageUrl(imageUrl)
                .imageSha256(hash)
                .detectedValue(result.value() != null ? result.value().setScale(2, RoundingMode.HALF_UP) : null)
                .confidence(result.confidence())
                .rawText(rawText)
                .readings(mustChoose ? write(result.readings()) : null)
                .requestedByUserId(SecurityContextUtils.getUserId())
                .tenantId(tenantId)
                .build());
        return toResponse(saved, usedRows);
    }

    /** Sets the value to one of the rows the server read. Can be changed until the photo is used. */
    @Transactional
    public OcrExtractionResponse select(UUID extractionId, int row) {
        OcrExtractionEntity extraction = findOwn(extractionId);
        List<OcrClient.Reading> readings = read(extraction.getReadings());
        if (row >= readings.size()) {
            throw new BusinessValidationException("Choose one of the readings found in the photo");
        }
        Set<Integer> usedRows = usedRows(extraction.getImageSha256(), extraction.getTenantId());
        if (extraction.getUsedAt() != null || usedRows.contains(row)) {
            throw alreadyUsed();
        }
        extraction.setSelectedReading(row);
        extraction.setDetectedValue(readings.get(row).value().setScale(2, RoundingMode.HALF_UP));
        extraction.setConfidence(readings.get(row).confidence());
        return toResponse(extractionRepository.save(extraction), usedRows);
    }

    /** Takes a photo's value for a reading. Each row of a photo counts once, and only for the person who took it. */
    @Transactional
    public OcrExtractionEntity use(UUID extractionId) {
        OcrExtractionEntity extraction = findOwn(extractionId);
        Set<Integer> usedRows = usedRows(extraction.getImageSha256(), extraction.getTenantId());
        boolean taken = extraction.getSelectedReading() == null
                ? !usedRows.isEmpty()
                : usedRows.contains(WHOLE_PHOTO) || usedRows.contains(extraction.getSelectedReading());
        if (extraction.getUsedAt() != null || taken) {
            throw alreadyUsed();
        }
        if (extraction.getDetectedValue() == null) {
            throw new BusinessValidationException(extraction.getReadings() != null
                    ? "This photo shows several readings. Choose the one for this nozzle"
                    : "No meter value was found in this photo. Take a clearer photo");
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

    private OcrExtractionEntity findOwn(UUID extractionId) {
        return extractionRepository.findByIdForUpdate(extractionId, SecurityContextUtils.getTenantId())
                .filter(e -> e.getRequestedByUserId().equals(SecurityContextUtils.getUserId()))
                .orElseThrow(() -> new ResourceNotFoundException("Meter photo not found"));
    }

    /** One photo can show two nozzles, so it may be used once for each of its rows. */
    private Set<Integer> usedRows(String imageHash, String tenantId) {
        return extractionRepository.findAllByImageSha256AndTenantIdAndUsedAtIsNotNull(imageHash, tenantId).stream()
                .map(e -> e.getSelectedReading() == null ? WHOLE_PHOTO : e.getSelectedReading())
                .collect(Collectors.toSet());
    }

    private OcrExtractionResponse toResponse(OcrExtractionEntity e, Set<Integer> usedRows) {
        List<OcrClient.Reading> readings = read(e.getReadings());
        List<OcrExtractionResponse.Option> options = IntStream.range(0, readings.size())
                .mapToObj(i -> new OcrExtractionResponse.Option(readings.get(i).label(), readings.get(i).value(),
                        readings.get(i).confidence(), usedRows.contains(i)))
                .toList();
        return new OcrExtractionResponse(e.getId(), e.getDetectedValue(), e.getConfidence(),
                e.getConfidence() < LOW_CONFIDENCE, e.getRawText(), e.getImageUrl(), options, e.getSelectedReading());
    }

    private String write(List<OcrClient.Reading> readings) {
        try {
            return objectMapper.writeValueAsString(readings);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException(e);
        }
    }

    private List<OcrClient.Reading> read(String readings) {
        if (readings == null) {
            return List.of();
        }
        try {
            return objectMapper.readValue(readings, new TypeReference<>() {
            });
        } catch (JsonProcessingException e) {
            throw new IllegalStateException(e);
        }
    }

    private static BusinessValidationException alreadyUsed() {
        return new BusinessValidationException("This photo was already used for another reading. Take a new photo");
    }

    private static String sha256(byte[] content) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(content));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }
}
