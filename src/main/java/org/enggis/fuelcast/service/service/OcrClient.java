package org.enggis.fuelcast.service.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.extern.slf4j.Slf4j;
import org.enggis.fuelcast.service.exception.BusinessValidationException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import java.math.BigDecimal;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;

/** Calls the Python OCR service. */
@Component
@Slf4j
public class OcrClient {

    /** One row of the display. The label may be empty. */
    public record Reading(String label, BigDecimal value, int confidence) {
    }

    /** Has no value but several readings when one screen shows more than one totalizer. */
    public record Result(BigDecimal value, int confidence, String rawText, List<Reading> readings) {
    }

    private final RestClient restClient;
    private final ObjectMapper objectMapper;

    public OcrClient(@Value("${fuelcast.app.ocr.base-url:${OCR_BASE_URL:http://127.0.0.1:8090}}") String baseUrl,
            @Value("${fuelcast.app.ocr.api-key:${OCR_API_KEY:}}") String apiKey, ObjectMapper objectMapper) {
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(Duration.ofSeconds(3));
        factory.setReadTimeout(Duration.ofSeconds(30));
        this.restClient = RestClient.builder().requestFactory(factory).baseUrl(baseUrl)
                .defaultHeader("X-Api-Key", apiKey).build();
        this.objectMapper = objectMapper;
    }

    public Result extract(byte[] image) {
        LinkedMultiValueMap<String, Object> body = new LinkedMultiValueMap<>();
        body.add("file", new ByteArrayResource(image) {
            @Override
            public String getFilename() {
                return "meter.jpg";
            }
        });
        try {
            String json = restClient.post().uri("/extract-meter").contentType(MediaType.MULTIPART_FORM_DATA).body(body)
                    .retrieve()
                    .onStatus(status -> status.value() == 422, (request, response) -> {
                        throw new BusinessValidationException("The file is not a readable photo");
                    })
                    .body(String.class);
            JsonNode node = objectMapper.readTree(json);
            List<Reading> readings = new ArrayList<>();
            for (JsonNode row : node.path("readings")) {
                readings.add(new Reading(row.path("label").asText(""), new BigDecimal(row.get("value").asText()),
                        row.path("confidence").asInt()));
            }
            return new Result(node.hasNonNull("value") ? new BigDecimal(node.get("value").asText()) : null,
                    node.path("confidence").asInt(), node.path("rawText").asText(""), readings);
        } catch (RestClientException | JsonProcessingException e) {
            log.error("OCR service call failed: {}", e.getMessage());
            throw new BusinessValidationException("The meter reading service is not available. Try again in a moment");
        }
    }
}
