package org.enggis.fuelcast.service.service;

import org.enggis.fuelcast.service.dto.request.ActivateAccountRequest;
import org.enggis.fuelcast.service.dto.request.ForgetPasswordRequest;
import org.enggis.fuelcast.service.dto.request.LoginRequest;
import org.enggis.fuelcast.service.dto.response.JwtResponse;

public interface LoginService {
    JwtResponse authenticateUser(LoginRequest loginRequest, String tenantId);
    void sendForgetPasswordOtp(String userName, String tenantId);
    void resetPasswordWithOtp(String otp, ForgetPasswordRequest request);
    void activateAccount(ActivateAccountRequest request);
    JwtResponse refreshAccessToken(String rawRefreshToken);
    void logout(String rawRefreshToken);
}

