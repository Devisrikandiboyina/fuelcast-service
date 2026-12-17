package org.enggis.fuelcast.service.mapper;

import org.enggis.fuelcast.service.dto.response.RoleResponse;
import org.enggis.fuelcast.service.entity.RoleEntity;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

@Mapper(componentModel = "spring")
public interface RoleMapper {
    @Mapping(target = "isActive", source = "active")
    RoleResponse toResponse(RoleEntity entity);
}
