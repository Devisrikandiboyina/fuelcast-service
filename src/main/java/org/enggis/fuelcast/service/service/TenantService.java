package org.enggis.fuelcast.service.service;

import org.enggis.fuelcast.service.dto.request.TenantRequest;
import org.enggis.fuelcast.service.dto.response.TenantResponse;

import java.util.List;

public interface TenantService {
    TenantResponse createTenant(TenantRequest request);
    List<TenantResponse> getAllTenants();
}

