package org.enggis.fuelcast.service.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.enggis.fuelcast.service.constants.AppConstants;
import org.enggis.fuelcast.service.dto.request.ActivateAccountRequest;
import org.enggis.fuelcast.service.dto.request.ForgetPasswordRequest;
import org.enggis.fuelcast.service.dto.request.LoginRequest;
import org.enggis.fuelcast.service.dto.request.RefreshTokenRequest;
import org.enggis.fuelcast.service.dto.response.ApiResponse;
import org.enggis.fuelcast.service.dto.response.JwtResponse;
import org.enggis.fuelcast.service.service.LoginService;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/auth")
@Slf4j
@RequiredArgsConstructor
@Validated
@Tag(name = "Authentication", description = "Common login, JWT refresh rotation, logout, activation & password reset")
public class LoginController {

    private final LoginService loginService;

    @PostMapping(value = "/login", produces = MediaType.APPLICATION_JSON_VALUE, consumes = MediaType.APPLICATION_JSON_VALUE)
    @Operation(summary = "User login", description = "Single common login for Admin, Distributor, Retailer, and Staff")
    public ResponseEntity<ApiResponse<JwtResponse>> authenticateUser(
            @RequestHeader(value = AppConstants.HEADER_TENANT_ID, required = false) String tenantId,
            @Valid @RequestBody LoginRequest loginRequest) {

        JwtResponse jwtResponse = loginService.authenticateUser(loginRequest, tenantId);
        return ResponseEntity.ok(ApiResponse.<JwtResponse>builder()
                .data(jwtResponse)
                .message("User logged in successfully")
                .build());
    }

    @PostMapping("/otp")
    @Operation(summary = "Send OTP for password reset")
    public ResponseEntity<ApiResponse<String>> sendForgetPasswordOtp(
            @RequestHeader(value = AppConstants.HEADER_TENANT_ID, required = false) String tenantId,
            @RequestParam String userName) {

        loginService.sendForgetPasswordOtp(userName, tenantId);
        return ResponseEntity.ok(ApiResponse.<String>builder()
                .data("Mail Sent Successfully")
                .message("OTP sent to email")
                .build());
    }

    @PutMapping("/forget-password")
    @Operation(summary = "Reset password using OTP")
    public ResponseEntity<ApiResponse<String>> resetPasswordWithOtp(
            @RequestParam String otp,
            @Valid @RequestBody ForgetPasswordRequest request) {

        loginService.resetPasswordWithOtp(otp, request);
        return ResponseEntity.ok(ApiResponse.<String>builder()
                .data("Successfully changed the password")
                .message("Password changed successfully")
                .build());
    }

    @PostMapping("/activate")
    @Operation(summary = "Activate newly onboarded account and set password")
    public ResponseEntity<ApiResponse<String>> activateAccount(@Valid @RequestBody ActivateAccountRequest request) {
        loginService.activateAccount(request);
        return ResponseEntity.ok(ApiResponse.<String>builder()
                .data("Account activated successfully")
                .message("Account activated successfully")
                .build());
    }

    @PostMapping("/refresh")
    @Operation(summary = "Refresh access token with session rotation")
    public ResponseEntity<ApiResponse<JwtResponse>> refreshAccessToken(@Valid @RequestBody RefreshTokenRequest request) {
        JwtResponse jwtResponse = loginService.refreshAccessToken(request.getRefreshToken());
        return ResponseEntity.ok(ApiResponse.<JwtResponse>builder()
                .data(jwtResponse)
                .message("Token refreshed successfully")
                .build());
    }

    @PostMapping("/logout")
    @Operation(summary = "Logout and revoke session family")
    public ResponseEntity<ApiResponse<String>> logout(@Valid @RequestBody RefreshTokenRequest request) {
        loginService.logout(request.getRefreshToken());
        return ResponseEntity.ok(ApiResponse.<String>builder()
                .data("Logged out successfully")
                .message("User logged out successfully")
                .build());
    }
}

