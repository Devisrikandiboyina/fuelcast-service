package org.enggis.fuelcast.service.service.impl;

import org.enggis.fuelcast.service.exception.BusinessValidationException;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.enggis.fuelcast.service.config.JwtService;
import org.enggis.fuelcast.service.constants.ErrorMessages;
import org.enggis.fuelcast.service.dto.request.ActivateAccountRequest;
import org.enggis.fuelcast.service.dto.request.ForgetPasswordRequest;
import org.enggis.fuelcast.service.dto.request.LoginRequest;
import org.enggis.fuelcast.service.dto.response.JwtResponse;
import org.enggis.fuelcast.service.dto.response.ModuleResponse;
import org.enggis.fuelcast.service.entity.UserAuthEntity;
import org.enggis.fuelcast.service.entity.UserEntity;
import org.enggis.fuelcast.service.entity.UserSessionEntity;
import org.enggis.fuelcast.service.enums.ModuleNames;
import org.enggis.fuelcast.service.enums.OperationType;
import org.enggis.fuelcast.service.exception.InvalidPasswordException;
import org.enggis.fuelcast.service.exception.SystemException;
import org.enggis.fuelcast.service.exception.UserNotFoundException;
import org.enggis.fuelcast.service.repository.UserAuthRepository;
import org.enggis.fuelcast.service.repository.UserSessionRepository;
import org.enggis.fuelcast.service.service.ApplicationLogService;
import org.enggis.fuelcast.service.service.LoginService;
import org.enggis.fuelcast.service.service.MailService;
import org.enggis.fuelcast.service.service.ModuleService;
import org.enggis.fuelcast.service.service.PermissionService;
import org.enggis.fuelcast.service.utils.TokenHashUtil;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;
import org.springframework.web.server.ResponseStatusException;

import java.security.SecureRandom;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

@Service
@Slf4j
@RequiredArgsConstructor
public class LoginServiceImpl implements LoginService {

    private static final long SESSION_DURATION_DAYS = 7;

    @Value("${fuelcast.app.jwtExpirationMs:3600000}")
    private long jwtExpirationMs;

    private final UserAuthRepository userAuthRepository;
    private final UserSessionRepository userSessionRepository;
    private final JwtService jwtService;
    private final PasswordEncoder passwordEncoder;
    private final PermissionService permissionService;
    private final ModuleService moduleService;
    private final MailService mailService;
    private final ApplicationLogService applicationLogService;
    private final SecureRandom secureRandom = new SecureRandom();

    @Override
    @Transactional
    public JwtResponse authenticateUser(LoginRequest loginRequest, String tenantId) {
        String username = loginRequest.getUserName() != null ? loginRequest.getUserName().trim().toLowerCase() : "";
        UserAuthEntity userAuth = findAccount(username, tenantId != null && !tenantId.isBlank() ? tenantId.trim() : null);

        if (!userAuth.isEnabled()) {
            throw new SystemException("User account is inactive, not activated, or deleted");
        }

        if (!passwordEncoder.matches(loginRequest.getPassword(), userAuth.getEncodedPassword())) {
            throw new InvalidPasswordException(ErrorMessages.INVALID_PASSWORD);
        }

        if (userAuth.getForgetPasswordOtp() != null) {
            userAuth.setForgetPasswordOtp(null);
            userAuth.setOtpExpiresAt(null);
            userAuthRepository.save(userAuth);
        }

        String accessToken = jwtService.generateToken(userAuth);
        String refreshToken = jwtService.generateRefreshToken(userAuth);
        UserSessionEntity session = createSession(userAuth, refreshToken, loginRequest.getIpAddress());

        String resolvedTenantId = userAuth.getTenantId();
        UUID userId = userAuth.getUser() != null ? userAuth.getUser().getId() : null;
        saveAuthenticationLog(resolvedTenantId, userId, userAuth.getUsername(), session.getFamilyId(),
                OperationType.LOGIN, loginRequest.getIpAddress());

        return buildJwtResponse(userAuth, accessToken, refreshToken, resolvedTenantId);
    }

    /** One login for every role. Accounts sign in with their email or with their registered phone number. */
    private UserAuthEntity findAccount(String username, String tenantId) {
        String digits = username.replaceAll("[\\s+-]", "");
        if (digits.matches("\\d{10,13}")) {
            List<UserAuthEntity> matches = userAuthRepository.findAllByPhone(digits.substring(digits.length() - 10), tenantId);
            if (matches.size() > 1) {
                throw new BusinessValidationException("This phone number belongs to more than one account. Sign in with your email");
            }
            return matches.stream().findFirst()
                    .orElseThrow(() -> new UserNotFoundException(ErrorMessages.USER_NOT_FOUND));
        }
        return (tenantId != null
                ? userAuthRepository.findByUserNameAndTenantIdAndIsDeletedFalse(username, tenantId)
                : userAuthRepository.findFirstByUserNameAndIsDeletedFalse(username))
                .orElseThrow(() -> new UserNotFoundException(ErrorMessages.USER_NOT_FOUND));
    }

    @Override
    @Transactional
    public void sendForgetPasswordOtp(String userName, String tenantId) {
        String cleanEmail = userName != null ? userName.trim().toLowerCase() : "";
        UserAuthEntity userAuth = (tenantId != null && !tenantId.isBlank())
                ? userAuthRepository.findByUserNameAndTenantIdAndIsDeletedFalse(cleanEmail, tenantId.trim())
                        .orElseThrow(() -> new UserNotFoundException(ErrorMessages.USER_NOT_FOUND_FOR_EMAIL + cleanEmail))
                : userAuthRepository.findFirstByUserNameAndIsDeletedFalse(cleanEmail)
                        .orElseThrow(() -> new UserNotFoundException(ErrorMessages.USER_NOT_FOUND_FOR_EMAIL + cleanEmail));

        String otp = String.format("%06d", secureRandom.nextInt(1_000_000));
        userAuth.setForgetPasswordOtp(otp);
        userAuth.setOtpExpiresAt(Instant.now().plus(15, ChronoUnit.MINUTES));
        userAuthRepository.save(userAuth);

        mailService.sendOtpEmail(userAuth.getUsername(), userAuth.fullName(), otp);
    }

    @Override
    @Transactional
    public void resetPasswordWithOtp(String otp, ForgetPasswordRequest request) {
        UserAuthEntity userAuth = userAuthRepository.findByForgetPasswordOtpAndIsDeletedFalse(otp)
                .orElseThrow(() -> new InvalidPasswordException(ErrorMessages.INVALID_OTP));

        if (!Objects.equals(userAuth.getForgetPasswordOtp(), otp)
                || (userAuth.getOtpExpiresAt() != null && userAuth.getOtpExpiresAt().isBefore(Instant.now()))) {
            throw new InvalidPasswordException(ErrorMessages.INVALID_OTP);
        }

        validateStrongPassword(request.getNewPassword(), request.getConfirmPassword());
        if (passwordEncoder.matches(request.getNewPassword(), userAuth.getEncodedPassword())) {
            throw new InvalidPasswordException("New password must be different from old password");
        }

        userAuth.setEncodedPassword(passwordEncoder.encode(request.getNewPassword()));
        userAuth.setForgetPasswordOtp(null);
        userAuth.setOtpExpiresAt(null);
        userAuthRepository.save(userAuth);
    }

    @Override
    @Transactional
    public void activateAccount(ActivateAccountRequest request) {
        UserAuthEntity userAuth = userAuthRepository.findByActivationTokenAndIsDeletedFalse(request.getToken())
                .orElseThrow(() -> new InvalidPasswordException("Invalid or expired activation token"));
        validateStrongPassword(request.getNewPassword(), request.getConfirmPassword());

        userAuth.setEncodedPassword(passwordEncoder.encode(request.getNewPassword()));
        userAuth.setActivationToken(null);
        userAuth.setActivated(true);
        userAuthRepository.save(userAuth);
    }

    @Override
    @Transactional(noRollbackFor = ResponseStatusException.class)
    public JwtResponse refreshAccessToken(String rawRefreshToken) {
        if (rawRefreshToken == null || rawRefreshToken.isBlank()) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Refresh token is required");
        }

        String tokenHash = TokenHashUtil.hash(rawRefreshToken);
        UserSessionEntity current = userSessionRepository.findByRefreshTokenHashForUpdate(tokenHash)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Invalid refresh token"));

        LocalDateTime now = LocalDateTime.now(ZoneOffset.UTC);
        if (!current.getExpiresAt().isAfter(now) || !current.getRefreshTokenExpiresAt().isAfter(now)) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Refresh token expired");
        }

        UserAuthEntity userAuth = current.getUser();
        if (userAuth == null) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Invalid user session");
        }

        if (current.isRevoked()) {
            revokeFamily(current.getFamilyId());
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Refresh token reuse detected");
        }

        if (!userAuth.isEnabled()) {
            revokeFamily(current.getFamilyId());
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "User account is inactive or deleted");
        }

        current.setRevoked(true);
        userSessionRepository.save(current);

        String newAccessToken = jwtService.generateToken(userAuth);
        String newRefreshToken = jwtService.generateRefreshToken(userAuth);

        UserSessionEntity nextSession = UserSessionEntity.builder()
                .familyId(current.getFamilyId())
                .user(userAuth)
                .refreshTokenHash(TokenHashUtil.hash(newRefreshToken))
                .createdAt(now)
                .expiresAt(current.getExpiresAt())
                .refreshTokenExpiresAt(current.getRefreshTokenExpiresAt())
                .revoked(false)
                .autoLogoutLogged(false)
                .ipAddress(current.getIpAddress())
                .build();
        userSessionRepository.save(nextSession);

        return buildJwtResponse(userAuth, newAccessToken, newRefreshToken, userAuth.getTenantId());
    }

    @Override
    @Transactional
    public void logout(String rawRefreshToken) {
        if (rawRefreshToken == null || rawRefreshToken.isBlank()) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Refresh token is required");
        }
        String tokenHash = TokenHashUtil.hash(rawRefreshToken);
        UserSessionEntity current = userSessionRepository.findByRefreshTokenHashForUpdate(tokenHash)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Invalid refresh token"));

        if (current.isRevoked()) {
            return;
        }
        LocalDateTime now = LocalDateTime.now(ZoneOffset.UTC);
        if (!current.getExpiresAt().isAfter(now) || !current.getRefreshTokenExpiresAt().isAfter(now)) {
            return;
        }

        UserAuthEntity userAuth = current.getUser();
        revokeFamily(current.getFamilyId());
        saveAuthenticationLog(
                userAuth.getTenantId(),
                userAuth.getUser() != null ? userAuth.getUser().getId() : null,
                userAuth.getUsername(),
                current.getFamilyId(),
                OperationType.LOGOUT,
                current.getIpAddress()
        );
    }

    private void validateStrongPassword(String newPassword, String confirmPassword) {
        if (newPassword == null || confirmPassword == null || !newPassword.equals(confirmPassword)) {
            throw new InvalidPasswordException(ErrorMessages.PASSWORD_MISMATCH_OR_EMPTY);
        }
        String strongPasswordRegex = "^(?=.*[a-z])(?=.*[A-Z])(?=.*\\d)(?=.*[^A-Za-z\\d\\s])\\S{8,}$";
        if (!newPassword.matches(strongPasswordRegex)) {
            throw new InvalidPasswordException(
                    "Password must contain at least 8 characters, one uppercase letter, " +
                            "one lowercase letter, one number, and one special character."
            );
        }
    }

    private void revokeFamily(String familyId) {
        List<UserSessionEntity> sessions = userSessionRepository.findAllByFamilyIdAndRevokedFalse(familyId);
        sessions.forEach(session -> session.setRevoked(true));
        userSessionRepository.saveAll(sessions);
    }

    private UserSessionEntity createSession(UserAuthEntity userAuth, String refreshToken, String ipAddress) {
        LocalDateTime now = LocalDateTime.now(ZoneOffset.UTC);
        LocalDateTime expiry = now.plusDays(SESSION_DURATION_DAYS);
        return userSessionRepository.save(UserSessionEntity.builder()
                .familyId(UUID.randomUUID().toString())
                .user(userAuth)
                .refreshTokenHash(TokenHashUtil.hash(refreshToken))
                .createdAt(now)
                .expiresAt(expiry)
                .refreshTokenExpiresAt(expiry)
                .revoked(false)
                .autoLogoutLogged(false)
                .ipAddress(ipAddress)
                .build());
    }

    private JwtResponse buildJwtResponse(
            UserAuthEntity userAuth,
            String accessToken,
            String refreshToken,
            String tenantId
    ) {
        UserEntity user = userAuth.getUser();
        UUID userId = user != null ? user.getId() : null;
        UUID roleId = userAuth.getRoleEntity() != null ? userAuth.getRoleEntity().getId() : null;
        Set<String> effectivePerms = permissionService.resolveEffectivePermissionKeys(userId, roleId, tenantId);
        List<ModuleResponse> modules = moduleService.getAccessibleModulesForPermissions(effectivePerms, tenantId);

        LocalDateTime loggedInAt = LocalDateTime.now(ZoneId.of("Asia/Kolkata"));
        LocalDateTime accessTokenExpiresAt = loggedInAt.plusNanos(jwtExpirationMs * 1_000_000);

        return JwtResponse.builder()
                .accessToken(accessToken)
                .refreshToken(refreshToken)
                .tokenType("Bearer")
                .username(userAuth.getUsername())
                .userId(userId)
                .fullName(userAuth.fullName())
                .role(userAuth.getRoleEntity() != null ? userAuth.getRoleEntity().getName() : null)
                .tenantId(tenantId)
                .distributorId(user != null ? user.getDistributorId() : null)
                .retailerId(user != null ? user.getRetailerId() : null)
                .assignedStationId(user != null ? user.getAssignedStationId() : null)
                .isBunkManager(user != null && user.isBunkManager())
                .modules(modules)
                .permissions(effectivePerms)
                .loggedInAt(loggedInAt)
                .accessTokenExpiresAt(accessTokenExpiresAt)
                .build();
    }

    private void saveAuthenticationLog(
            String tenantId, UUID userId, String userName, String familyId,
            OperationType operation, String ipAddress
    ) {
        HttpServletRequest request = RequestContextHolder.getRequestAttributes() instanceof ServletRequestAttributes attrs
                ? attrs.getRequest() : null;
        String userAgent = request != null ? request.getHeader("User-Agent") : null;
        if (userAgent != null && userAgent.length() > 512) {
            userAgent = userAgent.substring(0, 512);
        }
        String message = operation == OperationType.LOGIN
                ? "User logged in successfully"
                : "User logged out successfully";
        applicationLogService.saveLog(
                tenantId, message, userId, userName, operation, ModuleNames.AUTHENTICATION,
                "UserSession", UUID.fromString(familyId), null, null, ipAddress, userAgent
        );
    }
}

