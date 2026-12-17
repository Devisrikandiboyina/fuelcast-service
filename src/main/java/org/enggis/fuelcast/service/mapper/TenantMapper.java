package org.enggis.fuelcast.service.mapper;

import org.enggis.fuelcast.service.dto.response.TenantResponse;
import org.enggis.fuelcast.service.entity.TenantEntity;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

@Mapper(componentModel = "spring")
public interface TenantMapper {
    @Mapping(target = "isActive", source = "active")
    TenantResponse toResponse(TenantEntity entity);
}
