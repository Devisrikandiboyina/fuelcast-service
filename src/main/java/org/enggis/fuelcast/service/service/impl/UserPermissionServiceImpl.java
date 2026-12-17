package org.enggis.fuelcast.service.service.impl;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.enggis.fuelcast.service.config.JwtAuthenticationFilter.CustomUserDetails;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;

@Service
@Slf4j
@RequiredArgsConstructor
public class UserPermissionServiceImpl {

    public boolean hasPermission(Authentication authentication, String requestedPath) {
        if (authentication == null || !authentication.isAuthenticated()) {
            return false;
        }
        return authentication.getPrincipal() instanceof CustomUserDetails;
    }
}

