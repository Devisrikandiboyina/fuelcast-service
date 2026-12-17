package org.enggis.fuelcast.service.service.impl;

import lombok.RequiredArgsConstructor;
import org.enggis.fuelcast.service.annotation.Auditable;
import org.enggis.fuelcast.service.config.ApplicationLogAspect;
import org.enggis.fuelcast.service.constants.ErrorMessages;
import org.enggis.fuelcast.service.context.SecurityContextUtils;
import org.enggis.fuelcast.service.dto.request.StatusUpdateRequest;
import org.enggis.fuelcast.service.dto.request.UpdatePasswordRequest;
import org.enggis.fuelcast.service.dto.request.UserRequest;
import org.enggis.fuelcast.service.dto.response.ModuleResponse;
import org.enggis.fuelcast.service.dto.response.PermissionsResponse;
import org.enggis.fuelcast.service.dto.response.UserResponse;
import org.enggis.fuelcast.service.entity.*;
import org.enggis.fuelcast.service.enums.ModuleNames;
import org.enggis.fuelcast.service.enums.OperationType;
import org.enggis.fuelcast.service.exception.BusinessValidationException;
import org.enggis.fuelcast.service.exception.InvalidPasswordException;
import org.enggis.fuelcast.service.exception.ResourceNotFoundException;
import org.enggis.fuelcast.service.mapper.PermissionMapper;
import org.enggis.fuelcast.service.repository.*;
import org.enggis.fuelcast.service.service.MailService;
import org.enggis.fuelcast.service.service.ModuleService;
import org.enggis.fuelcast.service.service.PermissionService;
import org.enggis.fuelcast.service.service.UserService;
import org.enggis.fuelcast.service.utils.PasswordUtils;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class UserServiceImpl implements UserService {

    private final UserRepository userRepository;
    private final UserAuthRepository userAuthRepository;
    private final RoleRepository roleRepository;
    private final RolePermissionRepository rolePermissionRepository;
    private final UserPermissionRepository userPermissionRepository;
    private final UserExcludedPermissionRepository userExcludedPermissionRepository;
    private final PermissionService permissionService;
    private final ModuleService moduleService;
    private final PermissionMapper permissionMapper;
    private final PasswordEncoder passwordEncoder;
    private final MailService mailService;
    private final ApplicationLogAspect auditAspect;

    @Override
    @Transactional
    @Auditable(module = ModuleNames.USERS, operation = OperationType.CREATE)
    public UserResponse createUser(UserRequest request) {
        String tenantId = SecurityContextUtils.getTenantId();
        String email = request.getEmail().trim().toLowerCase();

        if (userRepository.existsByEmailIgnoreCaseAndTenantIdAndIsDeletedFalse(email, tenantId)) {
            throw new BusinessValidationException(ErrorMessages.USER_ALREADY_EXISTS_WITH_EMAIL + email);
        }

        RoleEntity role = roleRepository.findByIdAndTenantIdAndIsDeletedFalse(request.getRoleId(), tenantId)
                .orElseThrow(() -> new ResourceNotFoundException(ErrorMessages.ROLE_NOT_FOUND_WITH_ID + request.getRoleId()));

        UUID scopedDistributorId = SecurityContextUtils.isDistributor()
                ? SecurityContextUtils.getDistributorId()
                : request.getDistributorId();
        UUID scopedRetailerId = SecurityContextUtils.isRetailer()
                ? SecurityContextUtils.getRetailerId()
                : request.getRetailerId();

        UserEntity user = UserEntity.builder()
                .firstName(request.getFirstName().trim())
                .lastName(request.getLastName() != null ? request.getLastName().trim() : null)
                .phoneNumber(request.getPhoneNumber())
                .email(email)
                .role(role)
                .distributorId(scopedDistributorId)
                .retailerId(scopedRetailerId)
                .assignedStationId(request.getAssignedStationId())
                .isBunkManager(request.isBunkManager())
                .isActive(true)
                .tenantId(tenantId)
                .build();

        UserEntity savedUser = userRepository.save(user);

        String rawPassword = (request.getPassword() != null && !request.getPassword().isBlank())
                ? request.getPassword()
                : PasswordUtils.generateTemporaryPassword();
        String activationToken = request.isSendActivationEmail() ? UUID.randomUUID().toString() : null;

        UserAuthEntity userAuth = UserAuthEntity.builder()
                .userName(email)
                .firstName(savedUser.getFirstName())
                .lastName(savedUser.getLastName())
                .encodedPassword(passwordEncoder.encode(rawPassword))
                .user(savedUser)
                .roleEntity(role)
                .activationToken(activationToken)
                .isActivated(!request.isSendActivationEmail())
                .isActive(true)
                .tenantId(tenantId)
                .build();
        userAuthRepository.save(userAuth);

        if (request.isSendActivationEmail() && activationToken != null) {
            mailService.sendActivationEmail(email, userAuth.fullName(), activationToken);
        }

        auditAspect.record(savedUser.getId(), null, auditAspect.snapshot(savedUser));
        return toUserResponse(savedUser, true);
    }

    @Override
    @Transactional(readOnly = true)
    public UserResponse getCurrentUser() {
        UUID userId = SecurityContextUtils.getUserId();
        String tenantId = SecurityContextUtils.getTenantId();
        UserEntity user = userRepository.findByIdAndTenantIdAndIsDeletedFalse(userId, tenantId)
                .orElseThrow(() -> new ResourceNotFoundException(ErrorMessages.USER_NOT_FOUND_WITH_ID + userId));
        return toUserResponse(user, true);
    }

    @Override
    @Transactional(readOnly = true)
    public UserResponse getUserById(UUID userId) {
        String tenantId = SecurityContextUtils.getTenantId();
        UserEntity user = userRepository.findByIdAndTenantIdAndIsDeletedFalse(userId, tenantId)
                .orElseThrow(() -> new ResourceNotFoundException(ErrorMessages.USER_NOT_FOUND_WITH_ID + userId));
        return toUserResponse(user, true);
    }

    @Override
    @Transactional
    @Auditable(module = ModuleNames.USERS, operation = OperationType.UPDATE)
    public UserResponse updateUser(UUID userId, UserRequest request) {
        String tenantId = SecurityContextUtils.getTenantId();
        UserEntity user = userRepository.findByIdAndTenantIdAndIsDeletedFalse(userId, tenantId)
                .orElseThrow(() -> new ResourceNotFoundException(ErrorMessages.USER_NOT_FOUND_WITH_ID + userId));

        var before = auditAspect.snapshot(user);

        if (request.getFirstName() != null) user.setFirstName(request.getFirstName().trim());
        if (request.getLastName() != null) user.setLastName(request.getLastName().trim());
        if (request.getPhoneNumber() != null) user.setPhoneNumber(request.getPhoneNumber());
        if (request.getRoleId() != null) {
            RoleEntity role = roleRepository.findByIdAndTenantIdAndIsDeletedFalse(request.getRoleId(), tenantId)
                    .orElseThrow(() -> new ResourceNotFoundException(ErrorMessages.ROLE_NOT_FOUND_WITH_ID + request.getRoleId()));
            user.setRole(role);
            userAuthRepository.findByUserIdAndTenantIdAndIsDeletedFalse(userId, tenantId).ifPresent(auth -> {
                auth.setRoleEntity(role);
                auth.setFirstName(user.getFirstName());
                auth.setLastName(user.getLastName());
                userAuthRepository.save(auth);
            });
        }
        if (request.getAssignedStationId() != null) user.setAssignedStationId(request.getAssignedStationId());
        user.setBunkManager(request.isBunkManager());

        UserEntity updated = userRepository.save(user);
        auditAspect.record(updated.getId(), before, auditAspect.snapshot(updated));
        return toUserResponse(updated, true);
    }

    @Override
    @Transactional
    public UserResponse updateUserStatus(UUID userId, StatusUpdateRequest request) {
        String tenantId = SecurityContextUtils.getTenantId();
        UserEntity user = userRepository.findByIdAndTenantIdAndIsDeletedFalse(userId, tenantId)
                .orElseThrow(() -> new ResourceNotFoundException(ErrorMessages.USER_NOT_FOUND_WITH_ID + userId));
        user.setActive(request.getIsActive());
        UserEntity saved = userRepository.save(user);

        userAuthRepository.findByUserIdAndTenantIdAndIsDeletedFalse(userId, tenantId).ifPresent(auth -> {
            auth.setActive(request.getIsActive());
            userAuthRepository.save(auth);
        });
        return toUserResponse(saved, false);
    }

    @Override
    @Transactional
    public UserResponse updateTheme(UUID userId, Object theme) {
        String tenantId = SecurityContextUtils.getTenantId();
        UserEntity user = userRepository.findByIdAndTenantIdAndIsDeletedFalse(userId, tenantId)
                .orElseThrow(() -> new ResourceNotFoundException(ErrorMessages.USER_NOT_FOUND_WITH_ID + userId));
        user.setTheme(theme);
        return toUserResponse(userRepository.save(user), false);
    }

    @Override
    @Transactional
    public void updatePassword(UpdatePasswordRequest request) {
        if (!request.getNewPassword().equals(request.getConfirmPassword())) {
            throw new InvalidPasswordException(ErrorMessages.PASSWORD_MISMATCH_OR_EMPTY);
        }
        UUID userId = SecurityContextUtils.getUserId();
        String tenantId = SecurityContextUtils.getTenantId();
        UserAuthEntity userAuth = userAuthRepository.findByUserIdAndTenantIdAndIsDeletedFalse(userId, tenantId)
                .orElseThrow(() -> new ResourceNotFoundException(ErrorMessages.USER_NOT_FOUND_WITH_ID + userId));

        if (!passwordEncoder.matches(request.getOldPassword(), userAuth.getEncodedPassword())) {
            throw new InvalidPasswordException(ErrorMessages.INVALID_PASSWORD);
        }
        userAuth.setEncodedPassword(passwordEncoder.encode(request.getNewPassword()));
        userAuthRepository.save(userAuth);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<UserResponse> getAllUsersWithFilters(
            UUID roleId, UUID distributorId, UUID retailerId,
            String search, String isDeleted, Boolean isActive, int page, int size
    ) {
        String tenantId = SecurityContextUtils.getTenantId();
        Boolean deletedFilter = isDeleted == null || isDeleted.isBlank() ? Boolean.FALSE : Boolean.parseBoolean(isDeleted);
        UUID effectiveDistributorId = SecurityContextUtils.isDistributor() ? SecurityContextUtils.getDistributorId() : distributorId;
        UUID effectiveRetailerId = SecurityContextUtils.isRetailer() ? SecurityContextUtils.getRetailerId() : retailerId;

        PageRequest pageable = PageRequest.of(page, size);
        return userRepository.searchUsers(
                tenantId, roleId, effectiveDistributorId, effectiveRetailerId,
                deletedFilter, isActive, search == null || search.isBlank() ? null : search.trim(), pageable
        ).map(u -> toUserResponse(u, false));
    }

    private UserResponse toUserResponse(UserEntity user, boolean includeEntitlements) {
        UserResponse.UserResponseBuilder builder = UserResponse.builder()
                .id(user.getId())
                .tenantId(user.getTenantId())
                .firstName(user.getFirstName())
                .lastName(user.getLastName())
                .phoneNumber(user.getPhoneNumber())
                .email(user.getEmail())
                .roleId(user.getRole() != null ? user.getRole().getId() : null)
                .role(user.getRole() != null ? user.getRole().getName() : null)
                .distributorId(user.getDistributorId())
                .retailerId(user.getRetailerId())
                .assignedStationId(user.getAssignedStationId())
                .isBunkManager(user.isBunkManager())
                .isActive(user.isActive())
                .theme(user.getTheme());

        if (includeEntitlements) {
            UUID roleId = user.getRole() != null ? user.getRole().getId() : null;
            String tenantId = user.getTenantId();
            Set<String> effective = permissionService.resolveEffectivePermissionKeys(user.getId(), roleId, tenantId);
            List<ModuleResponse> modules = moduleService.getAccessibleModulesForPermissions(effective, tenantId);

            Set<PermissionsResponse> rolePerms = roleId == null ? Set.of() :
                    rolePermissionRepository.findAllByRoleIdAndTenantIdAndIsDeletedFalse(roleId, tenantId).stream()
                            .map(RolePermissionEntity::getPermission)
                            .map(permissionMapper::toResponse)
                            .collect(Collectors.toSet());
            Set<PermissionsResponse> userPerms = userPermissionRepository
                    .findAllByUserIdAndTenantIdAndIsDeletedFalse(user.getId(), tenantId).stream()
                    .map(UserPermissionEntity::getPermission)
                    .map(permissionMapper::toResponse)
                    .collect(Collectors.toSet());
            Set<PermissionsResponse> excludedPerms = userExcludedPermissionRepository
                    .findAllByUserIdAndTenantIdAndIsDeletedFalse(user.getId(), tenantId).stream()
                    .map(UserExcludedPermissionEntity::getPermission)
                    .map(permissionMapper::toResponse)
                    .collect(Collectors.toSet());

            builder.modules(modules)
                    .rolePermissions(rolePerms)
                    .userPermissions(userPerms)
                    .excludedPermissions(excludedPerms)
                    .effectivePermissions(effective);
        }
        return builder.build();
    }
}

