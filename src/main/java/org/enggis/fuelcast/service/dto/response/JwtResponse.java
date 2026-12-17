package org.enggis.fuelcast.service.dto.response;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Set;
import java.util.UUID;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class JwtResponse {

    private String accessToken;
    private String refreshToken;

    @Builder.Default
    private String tokenType = "Bearer";

    private String username;
    private UUID userId;
    private String fullName;
    private String role;
    private String tenantId;
    private UUID distributorId;
    private UUID retailerId;
    private UUID assignedStationId;
    private boolean isBunkManager;
    private List<ModuleResponse> modules;
    private Set<String> permissions;
    private LocalDateTime loggedInAt;
    private LocalDateTime accessTokenExpiresAt;
}

