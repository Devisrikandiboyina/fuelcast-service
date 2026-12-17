package org.enggis.fuelcast.service.context;

import org.enggis.fuelcast.service.config.JwtAuthenticationFilter.CustomUserDetails;
import org.enggis.fuelcast.service.constants.AppConstants;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;

import java.util.UUID;

public final class SecurityContextUtils {

    private SecurityContextUtils() {
    }

    public static CustomUserDetails getCurrentUserDetails() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication != null && authentication.getPrincipal() instanceof CustomUserDetails details) {
            return details;
        }
        throw new IllegalStateException("Authenticated user details are not available in SecurityContext");
    }

    public static String getTenantId() {
        return getCurrentUserDetails().getTenantId();
    }

    public static UUID getUserId() {
        return getCurrentUserDetails().getUserId();
    }

    public static String getUsername() {
        return getCurrentUserDetails().getUsername();
    }

    public static String getRole() {
        return getCurrentUserDetails().getRole();
    }

    public static UUID getDistributorId() {
        return getCurrentUserDetails().getDistributorId();
    }

    public static UUID getRetailerId() {
        return getCurrentUserDetails().getRetailerId();
    }

    public static UUID getAssignedStationId() {
        return getCurrentUserDetails().getAssignedStationId();
    }

    public static boolean isAdmin() {
        return AppConstants.ROLE_ADMIN.equalsIgnoreCase(getRole());
    }

    public static boolean isDistributor() {
        return AppConstants.ROLE_DISTRIBUTOR.equalsIgnoreCase(getRole());
    }

    public static boolean isRetailer() {
        return AppConstants.ROLE_RETAILER.equalsIgnoreCase(getRole());
    }

    public static boolean isStaff() {
        return AppConstants.ROLE_STAFF.equalsIgnoreCase(getRole());
    }

    public static boolean hasPermission(String permissionKey) {
        CustomUserDetails details = getCurrentUserDetails();
        return details.getPermissions() != null && details.getPermissions().contains(permissionKey);
    }
}

