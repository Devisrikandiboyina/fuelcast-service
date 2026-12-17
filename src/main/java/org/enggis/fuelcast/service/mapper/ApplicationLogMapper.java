package org.enggis.fuelcast.service.mapper;

import org.enggis.fuelcast.service.dto.response.ApplicationLogResponse;
import org.enggis.fuelcast.service.entity.ApplicationLogEntity;
import org.mapstruct.Mapper;

@Mapper(componentModel = "spring")
public interface ApplicationLogMapper {
    ApplicationLogResponse toResponse(ApplicationLogEntity entity);
}

