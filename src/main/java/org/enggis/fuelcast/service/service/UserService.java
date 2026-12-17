package org.enggis.fuelcast.service.service;

import org.enggis.fuelcast.service.dto.request.StatusUpdateRequest;
import org.enggis.fuelcast.service.dto.request.UpdatePasswordRequest;
import org.enggis.fuelcast.service.dto.request.UserRequest;
import org.enggis.fuelcast.service.dto.response.UserResponse;
import org.springframework.data.domain.Page;

import java.util.UUID;

public interface UserService {
    UserResponse createUser(UserRequest request);
    UserResponse getCurrentUser();
    UserResponse getUserById(UUID userId);
    UserResponse updateUser(UUID userId, UserRequest request);
    UserResponse updateUserStatus(UUID userId, StatusUpdateRequest request);
    UserResponse updateTheme(UUID userId, Object theme);
    void updatePassword(UpdatePasswordRequest request);
    Page<UserResponse> getAllUsersWithFilters(
            UUID roleId, UUID distributorId, UUID retailerId,
            String search, String isDeleted, Boolean isActive, int page, int size);
}

