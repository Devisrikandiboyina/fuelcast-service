package org.enggis.fuelcast.service.service.impl;

import lombok.RequiredArgsConstructor;
import org.enggis.fuelcast.service.context.SecurityContextUtils;
import org.enggis.fuelcast.service.dto.request.CreateDisputeRequest;
import org.enggis.fuelcast.service.dto.request.ResolveDisputeRequest;
import org.enggis.fuelcast.service.dto.response.DisputeDashboardResponse;
import org.enggis.fuelcast.service.dto.response.DisputeTicketResponse;
import org.enggis.fuelcast.service.entity.DisputeTicketEntity;
import org.enggis.fuelcast.service.entity.DistributorEntity;
import org.enggis.fuelcast.service.entity.RefillOrderEntity;
import org.enggis.fuelcast.service.entity.StationEntity;
import org.enggis.fuelcast.service.enums.DisputeCategory;
import org.enggis.fuelcast.service.enums.DisputeStatus;
import org.enggis.fuelcast.service.enums.OrderUrgency;
import org.enggis.fuelcast.service.exception.ResourceNotFoundException;
import org.enggis.fuelcast.service.repository.DisputeTicketRepository;
import org.enggis.fuelcast.service.repository.RefillOrderRepository;
import org.enggis.fuelcast.service.repository.StationRepository;
import org.enggis.fuelcast.service.service.DisputeTicketService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

@Service
@RequiredArgsConstructor
public class DisputeTicketServiceImpl implements DisputeTicketService {

    private final DistributorScopeHelper scopeHelper;
    private final DisputeTicketRepository disputeTicketRepository;
    private final StationRepository stationRepository;
    private final RefillOrderRepository refillOrderRepository;

    @Override
    @Transactional(readOnly = true)
    public DisputeDashboardResponse getDisputes(
            UUID distributorId, DisputeCategory category, DisputeStatus status, String search) {
        DistributorEntity distributor = scopeHelper.resolveDistributor(distributorId);
        List<DisputeTicketEntity> all = disputeTicketRepository
                .findAllByDistributorIdAndTenantIdAndIsDeletedFalseOrderByCreatedAtDesc(
                        distributor.getId(), distributor.getTenantId());
        return buildDisputeDashboard(all, category, status, search);
    }

    public DisputeDashboardResponse buildDisputeDashboard(
            List<DisputeTicketEntity> all, DisputeCategory category, DisputeStatus status, String search) {

        int actionRequired = 0;
        int resolved = 0;
        BigDecimal creditsCompensated = BigDecimal.ZERO;

        for (DisputeTicketEntity d : all) {
            if (d.getStatus() == DisputeStatus.RESOLVED) {
                resolved++;
                if (d.getCreditCompensated() != null) {
                    creditsCompensated = creditsCompensated.add(d.getCreditCompensated());
                }
            } else {
                actionRequired++;
            }
        }

        List<DisputeTicketResponse> filtered = all.stream()
                .filter(d -> category == null || d.getCategory() == category)
                .filter(d -> status == null || d.getStatus() == status)
                .filter(d -> search == null || search.isBlank()
                        || d.getTicketCode().toLowerCase().contains(search.trim().toLowerCase())
                        || d.getStation().getName().toLowerCase().contains(search.trim().toLowerCase())
                        || d.getRetailer().getOwnerName().toLowerCase().contains(search.trim().toLowerCase()))
                .map(this::toResponse)
                .toList();

        return DisputeDashboardResponse.builder()
                .totalComplaints(all.size())
                .actionRequiredCount(actionRequired)
                .resolvedCount(resolved)
                .creditsCompensatedTotal(creditsCompensated)
                .tickets(filtered)
                .build();
    }

    @Override
    @Transactional
    public DisputeTicketResponse createDispute(UUID distributorId, CreateDisputeRequest request) {
        DistributorEntity distributor = scopeHelper.resolveDistributor(distributorId);
        String tenantId = distributor.getTenantId();

        StationEntity station = stationRepository
                .findByIdAndDistributorIdAndTenantIdAndIsDeletedFalse(request.getStationId(), distributor.getId(), tenantId)
                .orElseThrow(() -> new ResourceNotFoundException("Station not found with id: " + request.getStationId()));

        return createDisputeForStation(station, request);
    }

    @Transactional
    public DisputeTicketResponse createDisputeForStation(StationEntity station, CreateDisputeRequest request) {
        String tenantId = station.getTenantId();
        RefillOrderEntity order = null;
        if (request.getRefillOrderId() != null) {
            order = refillOrderRepository
                    .findByIdAndDistributorIdAndTenantIdAndIsDeletedFalse(
                            request.getRefillOrderId(), station.getDistributor().getId(), tenantId)
                    .orElseThrow(() -> new ResourceNotFoundException("Refill order not found with id: " + request.getRefillOrderId()));
        }

        String code = "TKT-" + LocalDate.now().getYear() + "-" + (100 + ThreadLocalRandom.current().nextInt(900));
        DisputeTicketEntity ticket = disputeTicketRepository.save(DisputeTicketEntity.builder()
                .ticketCode(code)
                .distributor(station.getDistributor())
                .retailer(station.getRetailer())
                .station(station)
                .refillOrder(order)
                .tankerRegistration(order != null && order.getAssignedTanker() != null ? order.getAssignedTanker().getRegistrationNumber() : null)
                .driverName(order != null && order.getAssignedTanker() != null ? order.getAssignedTanker().getAssignedDriverName() : null)
                .driverPhone(order != null && order.getAssignedTanker() != null ? order.getAssignedTanker().getAssignedDriverPhone() : null)
                .category(request.getCategory())
                .severity(request.getSeverity() != null ? request.getSeverity() : OrderUrgency.HIGH)
                .status(DisputeStatus.ACTION_REQUIRED)
                .description(request.getDescription())
                .retailerRequestedAction(request.getRetailerRequestedAction())
                .creditCompensated(BigDecimal.ZERO)
                .tenantId(tenantId)
                .build());

        return toResponse(ticket);
    }

    @Override
    @Transactional
    public DisputeTicketResponse resolveDispute(UUID distributorId, UUID ticketId, ResolveDisputeRequest request) {
        DistributorEntity distributor = scopeHelper.resolveDistributor(distributorId);
        DisputeTicketEntity ticket = disputeTicketRepository
                .findByIdAndDistributorIdAndTenantIdAndIsDeletedFalse(ticketId, distributor.getId(), distributor.getTenantId())
                .orElseThrow(() -> new ResourceNotFoundException("Dispute ticket not found with id: " + ticketId));

        ticket.setJustificationNotes(request.getJustificationNotes());
        ticket.setCreditCompensated(request.getCreditCompensated() != null ? request.getCreditCompensated() : BigDecimal.ZERO);
        ticket.setStatus(DisputeStatus.RESOLVED);
        ticket.setResolvedAt(Instant.now());
        ticket.setResolvedByUserId(SecurityContextUtils.getUserId());

        return toResponse(disputeTicketRepository.save(ticket));
    }

    private DisputeTicketResponse toResponse(DisputeTicketEntity d) {
        return DisputeTicketResponse.builder()
                .id(d.getId())
                .ticketCode(d.getTicketCode())
                .distributorId(d.getDistributor().getId())
                .retailerId(d.getRetailer().getId())
                .retailerName(d.getRetailer().getOwnerName())
                .retailerPhone(d.getRetailer().getPhoneNumber())
                .stationId(d.getStation().getId())
                .stationName(d.getStation().getName())
                .refillOrderId(d.getRefillOrder() != null ? d.getRefillOrder().getId() : null)
                .orderCode(d.getRefillOrder() != null ? d.getRefillOrder().getOrderCode() : null)
                .tankerRegistration(d.getTankerRegistration())
                .driverName(d.getDriverName())
                .driverPhone(d.getDriverPhone())
                .category(d.getCategory())
                .severity(d.getSeverity())
                .status(d.getStatus())
                .description(d.getDescription())
                .retailerRequestedAction(d.getRetailerRequestedAction())
                .justificationNotes(d.getJustificationNotes())
                .creditCompensated(d.getCreditCompensated())
                .createdAt(d.getCreatedAt())
                .resolvedAt(d.getResolvedAt())
                .build();
    }
}

