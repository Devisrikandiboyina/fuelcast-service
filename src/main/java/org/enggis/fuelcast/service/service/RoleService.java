package org.enggis.fuelcast.service.service;

import org.enggis.fuelcast.service.dto.request.RoleRequest;
import org.enggis.fuelcast.service.dto.response.RoleResponse;
import org.springframework.data.domain.Page;

import java.util.UUID;

public interface RoleService {
    RoleResponse createRole(RoleRequest request);
    RoleResponse updateRole(UUID roleId, RoleRequest request);
    RoleResponse getRoleById(UUID roleId);
    Page<RoleResponse> getAllRoles(String name, int page, int size);
}

