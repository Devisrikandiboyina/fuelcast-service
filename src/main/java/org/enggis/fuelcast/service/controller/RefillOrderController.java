package org.enggis.fuelcast.service.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.enggis.fuelcast.service.dto.request.*;
import org.enggis.fuelcast.service.dto.response.ApiResponse;
import org.enggis.fuelcast.service.dto.response.RefillOrderResponse;
import org.enggis.fuelcast.service.dto.response.RefillPipelineResponse;
import org.enggis.fuelcast.service.dto.response.RefillScheduleResponse;
import org.enggis.fuelcast.service.enums.FuelType;
import org.enggis.fuelcast.service.enums.OrderUrgency;
import org.enggis.fuelcast.service.service.RefillOrderService;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/distributor/refills")
@RequiredArgsConstructor
@PreAuthorize("hasAnyRole('ADMIN', 'DISTRIBUTOR')")
@Tag(name = "Refill Pipeline & Schedule", description = "Refill logistics pipeline, tanker allocation, delivery confirmation & calendar schedule")
public class RefillOrderController {

    private final RefillOrderService refillOrderService;

    @GetMapping("/pipeline")
    @Operation(summary = "Get refill orders grouped by pipeline stage")
    public ResponseEntity<ApiResponse<RefillPipelineResponse>> getPipeline(
            @RequestParam(required = false) UUID distributorId,
            @RequestParam(required = false) String search,
            @RequestParam(required = false) FuelType fuelType,
            @RequestParam(required = false) OrderUrgency urgency) {
        return ResponseEntity.ok(ApiResponse.<RefillPipelineResponse>builder()
                .data(refillOrderService.getPipeline(distributorId, search, fuelType, urgency))
                .message("Refill pipeline fetched successfully")
                .build());
    }

    @PostMapping
    @Operation(summary = "Create new refill order request")
    public ResponseEntity<ApiResponse<RefillOrderResponse>> createOrder(
            @RequestParam(required = false) UUID distributorId,
            @Valid @RequestBody CreateRefillOrderRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.<RefillOrderResponse>builder()
                .data(refillOrderService.createOrder(distributorId, request))
                .message("Refill order created successfully")
                .build());
    }

    @PostMapping("/{orderId}/accept")
    @Operation(summary = "Accept or modify a retailer refill request")
    public ResponseEntity<ApiResponse<RefillOrderResponse>> acceptOrder(
            @RequestParam(required = false) UUID distributorId,
            @PathVariable UUID orderId,
            @RequestBody(required = false) AcceptRefillOrderRequest request) {
        return ResponseEntity.ok(ApiResponse.<RefillOrderResponse>builder()
                .data(refillOrderService.acceptOrder(distributorId, orderId, request))
                .message("Refill order accepted")
                .build());
    }

    @PostMapping("/{orderId}/reject")
    @Operation(summary = "Reject a refill request")
    public ResponseEntity<ApiResponse<RefillOrderResponse>> rejectOrder(
            @RequestParam(required = false) UUID distributorId,
            @PathVariable UUID orderId,
            @RequestParam(required = false) String reason) {
        return ResponseEntity.ok(ApiResponse.<RefillOrderResponse>builder()
                .data(refillOrderService.rejectOrder(distributorId, orderId, reason))
                .message("Refill order rejected")
                .build());
    }

    @PostMapping("/{orderId}/allocate-tanker")
    @Operation(summary = "Allocate a tanker to a depot-queued refill order")
    public ResponseEntity<ApiResponse<RefillOrderResponse>> allocateTanker(
            @RequestParam(required = false) UUID distributorId,
            @PathVariable UUID orderId,
            @Valid @RequestBody AllocateTankerRequest request) {
        return ResponseEntity.ok(ApiResponse.<RefillOrderResponse>builder()
                .data(refillOrderService.allocateTanker(distributorId, orderId, request))
                .message("Tanker allocated successfully")
                .build());
    }

    @PostMapping("/{orderId}/dispatch")
    @Operation(summary = "Dispatch tanker and mark order in transit")
    public ResponseEntity<ApiResponse<RefillOrderResponse>> dispatchOrder(
            @RequestParam(required = false) UUID distributorId,
            @PathVariable UUID orderId,
            @RequestBody(required = false) DispatchRefillOrderRequest request) {
        return ResponseEntity.ok(ApiResponse.<RefillOrderResponse>builder()
                .data(refillOrderService.dispatchOrder(distributorId, orderId, request))
                .message("Order dispatched successfully")
                .build());
    }

    @PostMapping("/{orderId}/decant")
    @Operation(summary = "Confirm decanted/delivered quantity and update tank balance")
    public ResponseEntity<ApiResponse<RefillOrderResponse>> decantOrder(
            @RequestParam(required = false) UUID distributorId,
            @PathVariable UUID orderId,
            @Valid @RequestBody DecantRefillOrderRequest request) {
        return ResponseEntity.ok(ApiResponse.<RefillOrderResponse>builder()
                .data(refillOrderService.decantOrder(distributorId, orderId, request))
                .message("Delivery decanted and tank balance updated")
                .build());
    }

    @GetMapping("/schedule")
    @Operation(summary = "Get refill delivery schedule calendar & optimization opportunities")
    public ResponseEntity<ApiResponse<RefillScheduleResponse>> getSchedule(
            @RequestParam(required = false) UUID distributorId,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate startDate,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate endDate,
            @RequestParam(required = false) FuelType fuelType) {
        return ResponseEntity.ok(ApiResponse.<RefillScheduleResponse>builder()
                .data(refillOrderService.getSchedule(distributorId, startDate, endDate, fuelType))
                .message("Refill schedule fetched successfully")
                .build());
    }

    @PostMapping("/schedule/combine")
    @Operation(summary = "Apply combined dispatch schedule for multiple orders onto one tanker")
    public ResponseEntity<ApiResponse<List<RefillOrderResponse>>> combineSchedule(
            @RequestParam(required = false) UUID distributorId,
            @Valid @RequestBody CombineScheduleRequest request) {
        return ResponseEntity.ok(ApiResponse.<List<RefillOrderResponse>>builder()
                .data(refillOrderService.combineSchedule(distributorId, request))
                .message("Combined dispatch schedule applied")
                .build());
    }
}

