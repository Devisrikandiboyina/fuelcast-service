package org.enggis.fuelcast.service.mapper;

import org.enggis.fuelcast.service.dto.response.PermissionsResponse;
import org.enggis.fuelcast.service.entity.PermissionEntity;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

@Mapper(componentModel = "spring")
public interface PermissionMapper {
    @Mapping(target = "moduleId", source = "module.id")
    @Mapping(target = "moduleKey", source = "module.moduleKey")
    @Mapping(target = "access", constant = "true")
    @Mapping(target = "isActive", source = "active")
    PermissionsResponse toResponse(PermissionEntity entity);
}
