package org.enggis.fuelcast.service.dto.response;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;
import java.util.Set;
import java.util.UUID;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class UserResponse {

    private UUID id;
    private String tenantId;
    private String firstName;
    private String lastName;
    private String phoneNumber;
    private String email;
    private UUID roleId;
    private String role;
    private UUID distributorId;
    private UUID retailerId;
    private UUID assignedStationId;
    private boolean isBunkManager;
    private boolean isActive;
    private Object theme;
    private List<ModuleResponse> modules;
    private Set<PermissionsResponse> rolePermissions;
    private Set<PermissionsResponse> userPermissions;
    private Set<PermissionsResponse> excludedPermissions;
    private Set<String> effectivePermissions;
}

