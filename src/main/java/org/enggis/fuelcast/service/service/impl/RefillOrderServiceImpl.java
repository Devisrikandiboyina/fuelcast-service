package org.enggis.fuelcast.service.service.impl;

import lombok.RequiredArgsConstructor;
import org.enggis.fuelcast.service.dto.request.*;
import org.enggis.fuelcast.service.dto.response.RefillOrderResponse;
import org.enggis.fuelcast.service.dto.response.RefillPipelineResponse;
import org.enggis.fuelcast.service.dto.response.RefillScheduleResponse;
import org.enggis.fuelcast.service.entity.*;
import org.enggis.fuelcast.service.enums.FuelType;
import org.enggis.fuelcast.service.enums.OrderUrgency;
import org.enggis.fuelcast.service.enums.RefillOrderStatus;
import org.enggis.fuelcast.service.enums.TankerStatus;
import org.enggis.fuelcast.service.exception.BusinessValidationException;
import org.enggis.fuelcast.service.exception.ResourceNotFoundException;
import org.enggis.fuelcast.service.repository.*;
import org.enggis.fuelcast.service.service.RefillOrderService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.*;
import java.util.concurrent.ThreadLocalRandom;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class RefillOrderServiceImpl implements RefillOrderService {

    private final DistributorScopeHelper scopeHelper;
    private final RefillOrderRepository refillOrderRepository;
    private final StationRepository stationRepository;
    private final FuelTankRepository fuelTankRepository;
    private final TankerRepository tankerRepository;
    private final OperationalAlertRepository operationalAlertRepository;

    @Override
    @Transactional(readOnly = true)
    public RefillPipelineResponse getPipeline(UUID distributorId, String search, FuelType fuelType, OrderUrgency urgency) {
        DistributorEntity distributor = scopeHelper.resolveDistributor(distributorId);
        List<RefillOrderEntity> orders = refillOrderRepository
                .findAllByDistributorIdAndTenantIdAndIsDeletedFalseOrderByCreatedAtDesc(distributor.getId(), distributor.getTenantId());

        List<RefillOrderEntity> filtered = orders.stream()
                .filter(o -> fuelType == null || o.getFuelType() == fuelType)
                .filter(o -> urgency == null || o.getUrgency() == urgency)
                .filter(o -> search == null || search.isBlank()
                        || o.getOrderCode().toLowerCase().contains(search.trim().toLowerCase())
                        || o.getStation().getName().toLowerCase().contains(search.trim().toLowerCase())
                        || (o.getStation().getCity() != null && o.getStation().getCity().toLowerCase().contains(search.trim().toLowerCase())))
                .toList();

        Map<RefillOrderStatus, List<RefillOrderResponse>> byStage = new EnumMap<>(RefillOrderStatus.class);
        Map<RefillOrderStatus, RefillPipelineResponse.StageSummary> stageSummaries = new EnumMap<>(RefillOrderStatus.class);

        for (RefillOrderStatus s : List.of(
                RefillOrderStatus.RETAILER_REQUEST,
                RefillOrderStatus.DEPOT_QUEUED,
                RefillOrderStatus.DISPATCHED,
                RefillOrderStatus.IN_TRANSIT,
                RefillOrderStatus.DELIVERED)) {
            byStage.put(s, new ArrayList<>());
            stageSummaries.put(s, new RefillPipelineResponse.StageSummary(0, BigDecimal.ZERO));
        }

        BigDecimal activeLiters = BigDecimal.ZERO;
        for (RefillOrderEntity o : filtered) {
            if (byStage.containsKey(o.getStatus())) {
                byStage.get(o.getStatus()).add(toResponse(o));
                BigDecimal qty = effectiveQuantity(o);
                RefillPipelineResponse.StageSummary summary = stageSummaries.get(o.getStatus());
                summary.setCount(summary.getCount() + 1);
                summary.setTotalLiters(summary.getTotalLiters().add(qty));
                activeLiters = activeLiters.add(qty);
            }
        }

        return RefillPipelineResponse.builder()
                .activePipelineLiters(activeLiters)
                .totalOrders(filtered.size())
                .stageSummaries(stageSummaries)
                .ordersByStage(byStage)
                .build();
    }

    @Override
    @Transactional
    public RefillOrderResponse createOrder(UUID distributorId, CreateRefillOrderRequest request) {
        DistributorEntity distributor = scopeHelper.resolveDistributor(distributorId);
        String tenantId = distributor.getTenantId();

        StationEntity station = stationRepository
                .findByIdAndDistributorIdAndTenantIdAndIsDeletedFalse(request.getStationId(), distributor.getId(), tenantId)
                .orElseThrow(() -> new ResourceNotFoundException("Station not found with id: " + request.getStationId()));

        return createOrderInternal(distributor, station, request);
    }

    @Transactional
    public RefillOrderResponse createOrderInternal(
            DistributorEntity distributor, StationEntity station, CreateRefillOrderRequest request) {
        String tenantId = distributor.getTenantId();
        FuelTankEntity tank = null;
        if (request.getTankId() != null) {
            tank = fuelTankRepository.findByIdAndDistributorIdAndTenantId(request.getTankId(), distributor.getId(), tenantId)
                    .orElseThrow(() -> new ResourceNotFoundException("Tank not found with id: " + request.getTankId()));
        }

        String code = "ORD-" + LocalDate.now().getYear() + "-" + (1000 + ThreadLocalRandom.current().nextInt(9000));
        RefillOrderEntity order = refillOrderRepository.save(RefillOrderEntity.builder()
                .orderCode(code)
                .distributor(distributor)
                .retailer(station.getRetailer())
                .station(station)
                .tank(tank)
                .fuelType(request.getFuelType())
                .requestedQuantityLiters(request.getRequestedQuantityLiters())
                .approvedQuantityLiters(request.getRequestedQuantityLiters())
                .status(RefillOrderStatus.RETAILER_REQUEST)
                .urgency(request.getUrgency() != null ? request.getUrgency() : OrderUrgency.NORMAL)
                .scheduledDate(request.getScheduledDate() != null ? request.getScheduledDate() : LocalDate.now().plusDays(station.getDeliveryLeadDays()))
                .notes(request.getNotes())
                .tenantId(tenantId)
                .build());

        return toResponse(order);
    }

    @Override
    @Transactional
    public RefillOrderResponse acceptOrder(UUID distributorId, UUID orderId, AcceptRefillOrderRequest request) {
        RefillOrderEntity order = loadOrder(distributorId, orderId);
        if (order.getStatus() != RefillOrderStatus.RETAILER_REQUEST) {
            throw new BusinessValidationException("Only RETAILER_REQUEST orders can be accepted");
        }
        if (request != null) {
            if (request.getApprovedQuantityLiters() != null && request.getApprovedQuantityLiters().signum() > 0) {
                order.setApprovedQuantityLiters(request.getApprovedQuantityLiters());
            }
            if (request.getScheduledDate() != null) {
                order.setScheduledDate(request.getScheduledDate());
            }
            if (request.getNotes() != null) {
                order.setNotes(request.getNotes());
            }
        }
        order.setStatus(RefillOrderStatus.DEPOT_QUEUED);
        return toResponse(refillOrderRepository.save(order));
    }

    @Override
    @Transactional
    public RefillOrderResponse rejectOrder(UUID distributorId, UUID orderId, String reason) {
        RefillOrderEntity order = loadOrder(distributorId, orderId);
        if (order.getStatus() == RefillOrderStatus.DELIVERED) {
            throw new BusinessValidationException("Cannot reject an already delivered order");
        }
        order.setStatus(RefillOrderStatus.REJECTED);
        order.setNotes(reason);
        return toResponse(refillOrderRepository.save(order));
    }

    @Override
    @Transactional
    public RefillOrderResponse allocateTanker(UUID distributorId, UUID orderId, AllocateTankerRequest request) {
        RefillOrderEntity order = loadOrder(distributorId, orderId);
        if (order.getStatus() != RefillOrderStatus.DEPOT_QUEUED && order.getStatus() != RefillOrderStatus.RETAILER_REQUEST) {
            throw new BusinessValidationException("Order must be in DEPOT_QUEUED or RETAILER_REQUEST to allocate a tanker");
        }
        TankerEntity tanker = tankerRepository
                .findByIdAndDistributorIdAndTenantIdAndIsDeletedFalse(
                        request.getTankerId(), order.getDistributor().getId(), order.getTenantId())
                .orElseThrow(() -> new ResourceNotFoundException("Tanker not found with id: " + request.getTankerId()));

        order.setAssignedTanker(tanker);
        if (request.getScheduledDate() != null) {
            order.setScheduledDate(request.getScheduledDate());
        }
        order.setStatus(RefillOrderStatus.DISPATCHED);

        tanker.setStatus(TankerStatus.LOADING_IN_DEPOT);
        tanker.setCurrentMission(order.getStation().getName() + " (" + order.getOrderCode() + ")");
        tankerRepository.save(tanker);

        return toResponse(refillOrderRepository.save(order));
    }

    @Override
    @Transactional
    public RefillOrderResponse dispatchOrder(UUID distributorId, UUID orderId, DispatchRefillOrderRequest request) {
        RefillOrderEntity order = loadOrder(distributorId, orderId);
        if (order.getStatus() != RefillOrderStatus.DISPATCHED || order.getAssignedTanker() == null) {
            throw new BusinessValidationException("Order must have an allocated tanker in DISPATCHED status");
        }
        order.setStatus(RefillOrderStatus.IN_TRANSIT);
        order.setDispatchedAt(Instant.now());
        if (request != null && request.getEstimatedArrivalAt() != null) {
            order.setEstimatedArrivalAt(request.getEstimatedArrivalAt());
        }
        if (request != null && request.getNotes() != null) {
            order.setNotes(request.getNotes());
        }

        TankerEntity tanker = order.getAssignedTanker();
        tanker.setStatus(TankerStatus.ON_THE_WAY);
        tanker.setCurrentMission(order.getStation().getName() + " - " + order.getStation().getAddress());
        tankerRepository.save(tanker);

        return toResponse(refillOrderRepository.save(order));
    }

    @Override
    @Transactional
    public RefillOrderResponse decantOrder(UUID distributorId, UUID orderId, DecantRefillOrderRequest request) {
        RefillOrderEntity order = loadOrder(distributorId, orderId);
        return decantOrderInternal(order, request);
    }

    @Transactional
    public RefillOrderResponse decantOrderInternal(RefillOrderEntity order, DecantRefillOrderRequest request) {
        if (order.getStatus() != RefillOrderStatus.IN_TRANSIT && order.getStatus() != RefillOrderStatus.DISPATCHED) {
            throw new BusinessValidationException("Order must be IN_TRANSIT or DISPATCHED to confirm delivery");
        }
        if (order.getStatus() == RefillOrderStatus.DELIVERED) {
            throw new BusinessValidationException("Order delivery has already been confirmed");
        }

        BigDecimal expected = effectiveQuantity(order);
        BigDecimal delivered = request.getDeliveredQuantityLiters();
        order.setDeliveredQuantityLiters(delivered);
        order.setVarianceLiters(delivered.subtract(expected));
        order.setDeliveredAt(Instant.now());
        order.setChallanNumber(request.getChallanNumber());
        order.setChallanUrl(request.getChallanUrl());
        if (request.getNotes() != null) {
            order.setNotes(request.getNotes());
        }
        order.setStatus(RefillOrderStatus.DELIVERED);

        // Update tank balance on confirmed receipt, respecting capacity
        if (order.getTank() != null) {
            FuelTankEntity tank = order.getTank();
            BigDecimal updatedVolume = tank.getCurrentVolumeLiters().add(delivered);
            if (updatedVolume.compareTo(tank.getCapacityLiters()) > 0) {
                throw new BusinessValidationException("Delivered quantity exceeds tank capacity (" + tank.getCapacityLiters() + " L)");
            }
            tank.setCurrentVolumeLiters(updatedVolume);
            tank.setLastDipSyncAt(Instant.now());
            fuelTankRepository.save(tank);

            operationalAlertRepository.findAllByTankIdAndCategoryIsNullAndResolvedFalseAndIsDeletedFalse(tank.getId()).forEach(alert -> {
                if (tank.computeDaysLeft() >= 3.0) {
                    alert.setResolved(true);
                    alert.setResolvedAt(Instant.now());
                    operationalAlertRepository.save(alert);
                }
            });
        }

        if (order.getAssignedTanker() != null) {
            TankerEntity tanker = order.getAssignedTanker();
            tanker.setStatus(TankerStatus.AVAILABLE);
            tanker.setCurrentMission("Free at depot standby");
            tankerRepository.save(tanker);
        }

        return toResponse(refillOrderRepository.save(order));
    }

    @Override
    @Transactional(readOnly = true)
    public RefillScheduleResponse getSchedule(UUID distributorId, LocalDate startDate, LocalDate endDate, FuelType fuelType) {
        DistributorEntity distributor = scopeHelper.resolveDistributor(distributorId);
        LocalDate effectiveStart = startDate != null ? startDate : LocalDate.now().minusDays(2);
        LocalDate effectiveEnd = endDate != null ? endDate : effectiveStart.plusDays(6);

        List<RefillOrderEntity> orders = refillOrderRepository
                .findAllByDistributorIdAndTenantIdAndScheduledDateBetweenAndIsDeletedFalse(
                        distributor.getId(), distributor.getTenantId(), effectiveStart, effectiveEnd);

        Map<LocalDate, List<RefillOrderResponse>> byDate = new TreeMap<>();
        for (LocalDate d = effectiveStart; !d.isAfter(effectiveEnd); d = d.plusDays(1)) {
            byDate.put(d, new ArrayList<>());
        }
        orders.stream()
                .filter(o -> fuelType == null || o.getFuelType() == fuelType)
                .filter(o -> o.getStatus() != RefillOrderStatus.REJECTED && o.getStatus() != RefillOrderStatus.CANCELLED)
                .forEach(o -> byDate.computeIfAbsent(o.getScheduledDate(), k -> new ArrayList<>()).add(toResponse(o)));

        List<RefillScheduleResponse.OptimizationOpportunity> opportunities = computeOptimizationOpportunities(
                distributor, orders);

        return RefillScheduleResponse.builder()
                .startDate(effectiveStart)
                .endDate(effectiveEnd)
                .scheduleByDate(byDate)
                .optimizationOpportunities(opportunities)
                .build();
    }

    @Override
    @Transactional
    public List<RefillOrderResponse> combineSchedule(UUID distributorId, CombineScheduleRequest request) {
        DistributorEntity distributor = scopeHelper.resolveDistributor(distributorId);
        TankerEntity tanker = tankerRepository
                .findByIdAndDistributorIdAndTenantIdAndIsDeletedFalse(
                        request.getTankerId(), distributor.getId(), distributor.getTenantId())
                .orElseThrow(() -> new ResourceNotFoundException("Tanker not found with id: " + request.getTankerId()));

        List<RefillOrderEntity> orders = new ArrayList<>();
        BigDecimal totalVolume = BigDecimal.ZERO;
        for (UUID orderId : request.getOrderIds()) {
            RefillOrderEntity order = loadOrder(distributor.getId(), orderId);
            totalVolume = totalVolume.add(effectiveQuantity(order));
            orders.add(order);
        }

        if (totalVolume.compareTo(BigDecimal.valueOf(tanker.getTotalCapacityLiters())) > 0) {
            throw new BusinessValidationException("Combined order volume (" + totalVolume
                    + " L) exceeds tanker capacity (" + tanker.getTotalCapacityLiters() + " L)");
        }

        for (RefillOrderEntity order : orders) {
            order.setAssignedTanker(tanker);
            order.setScheduledDate(request.getScheduledDate());
            order.setStatus(RefillOrderStatus.DISPATCHED);
        }
        tanker.setStatus(TankerStatus.LOADING_IN_DEPOT);
        tanker.setCurrentMission("Combined route (" + orders.size() + " stations)");
        tankerRepository.save(tanker);

        return refillOrderRepository.saveAll(orders).stream().map(this::toResponse).toList();
    }

    private List<RefillScheduleResponse.OptimizationOpportunity> computeOptimizationOpportunities(
            DistributorEntity distributor, List<RefillOrderEntity> orders) {
        List<TankerEntity> availableTankers = tankerRepository
                .findAllByDistributorIdAndTenantIdAndIsDeletedFalse(distributor.getId(), distributor.getTenantId())
                .stream().filter(t -> t.getStatus() == TankerStatus.AVAILABLE).toList();
        if (availableTankers.isEmpty()) {
            return List.of();
        }

        Map<String, List<RefillOrderEntity>> unassignedByCity = orders.stream()
                .filter(o -> o.getAssignedTanker() == null
                        && (o.getStatus() == RefillOrderStatus.RETAILER_REQUEST || o.getStatus() == RefillOrderStatus.DEPOT_QUEUED)
                        && o.getStation().getCity() != null)
                .collect(Collectors.groupingBy(o -> o.getStation().getCity()));

        List<RefillScheduleResponse.OptimizationOpportunity> list = new ArrayList<>();
        TankerEntity primaryTanker = availableTankers.getFirst();

        for (Map.Entry<String, List<RefillOrderEntity>> entry : unassignedByCity.entrySet()) {
            if (entry.getValue().size() >= 2) {
                BigDecimal sum = entry.getValue().stream().map(this::effectiveQuantity).reduce(BigDecimal.ZERO, BigDecimal::add);
                if (sum.compareTo(BigDecimal.valueOf(primaryTanker.getTotalCapacityLiters())) <= 0) {
                    list.add(RefillScheduleResponse.OptimizationOpportunity.builder()
                            .title("Combined Dispatch Opportunity - " + entry.getKey())
                            .description("Combine " + entry.getValue().size() + " pending orders in " + entry.getKey()
                                    + " (" + sum + " L total) into Tanker " + primaryTanker.getRegistrationNumber())
                            .city(entry.getKey())
                            .suggestedTankerId(primaryTanker.getId())
                            .suggestedTankerRegistration(primaryTanker.getRegistrationNumber())
                            .suggestedTankerCapacityLiters(primaryTanker.getTotalCapacityLiters())
                            .orderIds(entry.getValue().stream().map(RefillOrderEntity::getId).toList())
                            .combinedVolumeLiters(sum)
                            .build());
                }
            }
        }
        return list;
    }

    private RefillOrderEntity loadOrder(UUID distributorId, UUID orderId) {
        DistributorEntity distributor = scopeHelper.resolveDistributor(distributorId);
        return refillOrderRepository
                .findByIdAndDistributorIdAndTenantIdAndIsDeletedFalse(orderId, distributor.getId(), distributor.getTenantId())
                .orElseThrow(() -> new ResourceNotFoundException("Refill order not found with id: " + orderId));
    }

    private BigDecimal effectiveQuantity(RefillOrderEntity order) {
        return order.getApprovedQuantityLiters() != null
                ? order.getApprovedQuantityLiters()
                : order.getRequestedQuantityLiters();
    }

    public RefillOrderResponse toResponse(RefillOrderEntity o) {
        String loc = String.join(", ",
                Arrays.stream(new String[]{o.getStation().getAddress(), o.getStation().getCity()})
                        .filter(Objects::nonNull).filter(s -> !s.isBlank()).toList());

        return RefillOrderResponse.builder()
                .id(o.getId())
                .orderCode(o.getOrderCode())
                .distributorId(o.getDistributor().getId())
                .retailerId(o.getRetailer().getId())
                .retailerName(o.getRetailer().getOwnerName())
                .stationId(o.getStation().getId())
                .stationName(o.getStation().getName())
                .stationLocation(loc)
                .tankId(o.getTank() != null ? o.getTank().getId() : null)
                .fuelType(o.getFuelType())
                .requestedQuantityLiters(o.getRequestedQuantityLiters())
                .approvedQuantityLiters(o.getApprovedQuantityLiters())
                .deliveredQuantityLiters(o.getDeliveredQuantityLiters())
                .varianceLiters(o.getVarianceLiters())
                .status(o.getStatus())
                .urgency(o.getUrgency())
                .assignedTankerId(o.getAssignedTanker() != null ? o.getAssignedTanker().getId() : null)
                .assignedTankerRegistration(o.getAssignedTanker() != null ? o.getAssignedTanker().getRegistrationNumber() : null)
                .scheduledDate(o.getScheduledDate())
                .estimatedArrivalAt(o.getEstimatedArrivalAt())
                .dispatchedAt(o.getDispatchedAt())
                .deliveredAt(o.getDeliveredAt())
                .challanNumber(o.getChallanNumber())
                .challanUrl(o.getChallanUrl())
                .notes(o.getNotes())
                .createdAt(o.getCreatedAt())
                .build();
    }
}

