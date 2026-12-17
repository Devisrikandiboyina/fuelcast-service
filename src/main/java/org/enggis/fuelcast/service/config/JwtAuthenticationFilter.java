package org.enggis.fuelcast.service.config;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.enggis.fuelcast.service.entity.UserAuthEntity;
import org.enggis.fuelcast.service.entity.UserEntity;
import org.enggis.fuelcast.service.repository.RolePermissionRepository;
import org.enggis.fuelcast.service.repository.UserAuthRepository;
import org.enggis.fuelcast.service.repository.UserExcludedPermissionRepository;
import org.enggis.fuelcast.service.repository.UserPermissionRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.authentication.WebAuthenticationDetailsSource;
import org.springframework.stereotype.Component;
import org.springframework.util.AntPathMatcher;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.*;

@Slf4j
@Component
@RequiredArgsConstructor
public class JwtAuthenticationFilter extends OncePerRequestFilter {

    private final JwtService jwtService;
    private final UserAuthRepository userAuthRepository;
    private final RolePermissionRepository rolePermissionRepository;
    private final UserPermissionRepository userPermissionRepository;
    private final UserExcludedPermissionRepository userExcludedPermissionRepository;

    @Value("${fuelcast.app.white.list.urls:}")
    private String[] whiteListUrls;

    private final AntPathMatcher pathMatcher = new AntPathMatcher();
    private volatile List<String> cleanWhiteListUrls;

    @Override
    protected void doFilterInternal(
            HttpServletRequest request,
            HttpServletResponse response,
            FilterChain filterChain
    ) throws ServletException, IOException {

        String path = request.getRequestURI();
        String servletPath = request.getServletPath();

        boolean isWhitelisted = getCleanWhiteListUrls().stream()
                .anyMatch(pattern -> pathMatcher.match(pattern, path) || pathMatcher.match(pattern, servletPath));

        if (isWhitelisted) {
            filterChain.doFilter(request, response);
            return;
        }

        String authHeader = request.getHeader("Authorization");
        if (authHeader == null || !authHeader.startsWith("Bearer ")) {
            filterChain.doFilter(request, response);
            return;
        }

        String token = authHeader.substring(7);

        try {
            JwtService.TokenClaims claims = jwtService.extractAllTokenClaims(token);
            request.setAttribute(JwtService.REQUEST_ATTR_CLAIMS, claims);
            String username = claims.username();
            String tenantId = claims.tenantId();
            if (tenantId == null || tenantId.isBlank() || username == null) {
                filterChain.doFilter(request, response);
                return;
            }

            if (SecurityContextHolder.getContext().getAuthentication() == null) {
                Optional<UserAuthEntity> userAuthOptional = userAuthRepository
                        .findByUserNameAndTenantIdAndIsDeletedFalse(username, tenantId.trim());

                if (userAuthOptional.isPresent()) {
                    UserAuthEntity userAuth = userAuthOptional.get();

                    if (jwtService.isTokenValid(token, userAuth) && userAuth.isEnabled()) {
                        Set<String> effectivePermissionKeys = new LinkedHashSet<>();
                        List<GrantedAuthority> authorities = new ArrayList<>();
                        String roleName = null;

                        if (userAuth.getRoleEntity() != null && userAuth.getRoleEntity().getName() != null) {
                            roleName = userAuth.getRoleEntity().getName().trim().toUpperCase(Locale.ROOT);
                            authorities.add(new SimpleGrantedAuthority("ROLE_" + roleName));
                            authorities.add(new SimpleGrantedAuthority(roleName));

                            List<String> rolePermKeys = rolePermissionRepository
                                    .findPermissionKeysByRole(userAuth.getRoleEntity(), tenantId);
                            if (rolePermKeys != null) {
                                rolePermKeys.stream()
                                        .filter(Objects::nonNull)
                                        .map(String::trim)
                                        .filter(s -> !s.isBlank())
                                        .forEach(effectivePermissionKeys::add);
                            }
                        }

                        UserEntity user = userAuth.getUser();
                        UUID userId = user != null ? user.getId() : null;

                        if (userId != null) {
                            List<String> userPermKeys = userPermissionRepository
                                    .findPermissionKeysByUserId(userId, tenantId);
                            if (userPermKeys != null) {
                                userPermKeys.stream()
                                        .filter(Objects::nonNull)
                                        .map(String::trim)
                                        .filter(s -> !s.isBlank())
                                        .forEach(effectivePermissionKeys::add);
                            }

                            List<String> excludedKeys = userExcludedPermissionRepository
                                    .findExcludedPermissionKeysByUserId(userId, tenantId);
                            if (excludedKeys != null) {
                                excludedKeys.stream()
                                        .filter(Objects::nonNull)
                                        .map(String::trim)
                                        .forEach(effectivePermissionKeys::remove);
                            }
                        }

                        for (String permKey : effectivePermissionKeys) {
                            authorities.add(new SimpleGrantedAuthority(permKey));
                        }

                        String resolvedTenantId = userAuth.getTenantId() != null ? userAuth.getTenantId() : tenantId;
                        UUID distributorId = user != null ? user.getDistributorId() : null;
                        UUID retailerId = user != null ? user.getRetailerId() : null;
                        UUID assignedStationId = user != null ? user.getAssignedStationId() : null;
                        boolean isBunkManager = user != null && user.isBunkManager();

                        CustomUserDetails userDetails = new CustomUserDetails(
                                userId,
                                username,
                                resolvedTenantId,
                                roleName,
                                distributorId,
                                retailerId,
                                assignedStationId,
                                isBunkManager,
                                effectivePermissionKeys,
                                authorities
                        );

                        UsernamePasswordAuthenticationToken authToken = new UsernamePasswordAuthenticationToken(
                                userDetails,
                                null,
                                authorities
                        );
                        authToken.setDetails(new WebAuthenticationDetailsSource().buildDetails(request));
                        SecurityContextHolder.getContext().setAuthentication(authToken);
                    }
                }
            }
        } catch (Exception e) {
            log.warn("Failed to process JWT token for path {}: {}", path, e.getMessage());
        }

        filterChain.doFilter(request, response);
    }

    private List<String> getCleanWhiteListUrls() {
        List<String> cached = cleanWhiteListUrls;
        if (cached != null) {
            return cached;
        }
        if (whiteListUrls == null || whiteListUrls.length == 0) {
            cleanWhiteListUrls = List.of();
            return cleanWhiteListUrls;
        }
        cleanWhiteListUrls = Arrays.stream(whiteListUrls)
                .flatMap(u -> Arrays.stream(u.split(",")))
                .map(String::trim)
                .filter(s -> !s.isEmpty())
                .toList();
        return cleanWhiteListUrls;
    }

    @Data
    @AllArgsConstructor
    public static class CustomUserDetails {
        private final UUID userId;
        private final String username;
        private final String tenantId;
        private final String role;
        private final UUID distributorId;
        private final UUID retailerId;
        private final UUID assignedStationId;
        private final boolean bunkManager;
        private final Set<String> permissions;
        private final List<GrantedAuthority> authorities;
    }
}

