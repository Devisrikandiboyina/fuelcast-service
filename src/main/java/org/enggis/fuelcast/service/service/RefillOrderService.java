package org.enggis.fuelcast.service.service;

import org.enggis.fuelcast.service.dto.request.*;
import org.enggis.fuelcast.service.dto.response.RefillOrderResponse;
import org.enggis.fuelcast.service.dto.response.RefillPipelineResponse;
import org.enggis.fuelcast.service.dto.response.RefillScheduleResponse;
import org.enggis.fuelcast.service.enums.FuelType;
import org.enggis.fuelcast.service.enums.OrderUrgency;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

public interface RefillOrderService {
    RefillPipelineResponse getPipeline(UUID distributorId, String search, FuelType fuelType, OrderUrgency urgency);
    RefillOrderResponse createOrder(UUID distributorId, CreateRefillOrderRequest request);
    RefillOrderResponse acceptOrder(UUID distributorId, UUID orderId, AcceptRefillOrderRequest request);
    RefillOrderResponse rejectOrder(UUID distributorId, UUID orderId, String reason);
    RefillOrderResponse allocateTanker(UUID distributorId, UUID orderId, AllocateTankerRequest request);
    RefillOrderResponse dispatchOrder(UUID distributorId, UUID orderId, DispatchRefillOrderRequest request);
    RefillOrderResponse decantOrder(UUID distributorId, UUID orderId, DecantRefillOrderRequest request);
    RefillScheduleResponse getSchedule(UUID distributorId, LocalDate startDate, LocalDate endDate, FuelType fuelType);
    List<RefillOrderResponse> combineSchedule(UUID distributorId, CombineScheduleRequest request);
}

