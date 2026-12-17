package org.enggis.fuelcast.service.dto.request;

import jakarta.validation.constraints.NotEmpty;
import lombok.Data;

import java.util.List;
import java.util.UUID;

@Data
public class RevokePermissionsRequest {

    @NotEmpty(message = "Permission IDs are required")
    private List<UUID> permissionIds;
}

