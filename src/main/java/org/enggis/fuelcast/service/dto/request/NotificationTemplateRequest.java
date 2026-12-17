package org.enggis.fuelcast.service.dto.request;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

@Data
public class NotificationTemplateRequest {

    @NotBlank(message = "Template type is required")
    private String templateType;

    private String language = "EN";
    private String title;

    @NotBlank(message = "Message body is required")
    private String messageBody;

    private Boolean isActive = true;
}

