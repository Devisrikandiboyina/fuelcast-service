package org.enggis.fuelcast.service.dto.response;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;
import java.util.UUID;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ModuleResponse {

    private UUID id;
    private String moduleKey;
    private String name;
    private String routePath;
    private String icon;
    private int displayOrder;
    private String description;
    private boolean isActive;
    private List<String> actions;
}

