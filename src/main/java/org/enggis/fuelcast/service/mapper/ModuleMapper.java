package org.enggis.fuelcast.service.mapper;

import org.enggis.fuelcast.service.dto.response.ModuleResponse;
import org.enggis.fuelcast.service.entity.ModuleEntity;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

@Mapper(componentModel = "spring")
public interface ModuleMapper {
    @Mapping(target = "actions", ignore = true)
    @Mapping(target = "isActive", source = "active")
    ModuleResponse toResponse(ModuleEntity entity);
}
