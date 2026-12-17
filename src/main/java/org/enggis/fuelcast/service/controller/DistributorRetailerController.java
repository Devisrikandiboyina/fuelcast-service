package org.enggis.fuelcast.service.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.enggis.fuelcast.service.dto.request.OnboardRetailerRequest;
import org.enggis.fuelcast.service.dto.response.ApiResponse;
import org.enggis.fuelcast.service.dto.response.RefillOrderResponse;
import org.enggis.fuelcast.service.dto.response.RetailerManagementResponse;
import org.enggis.fuelcast.service.dto.response.RetailerResponse;
import org.enggis.fuelcast.service.service.DistributorRetailerService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/distributor/retailers")
@RequiredArgsConstructor
@PreAuthorize("hasAnyRole('ADMIN', 'DISTRIBUTOR')")
@Tag(name = "Retailer Management", description = "Onboard station retailers, subscription plans, credit limits & refills")
public class DistributorRetailerController {

    private final DistributorRetailerService retailerService;

    @GetMapping
    @Operation(summary = "Get retailer summary KPIs and list")
    public ResponseEntity<ApiResponse<RetailerManagementResponse>> getRetailers(
            @RequestParam(required = false) UUID distributorId,
            @RequestParam(required = false) String search) {
        return ResponseEntity.ok(ApiResponse.<RetailerManagementResponse>builder()
                .data(retailerService.getRetailers(distributorId, search))
                .message("Retailers fetched successfully")
                .build());
    }

    @PostMapping
    @Operation(summary = "Onboard a new station retailer and provision login account")
    public ResponseEntity<ApiResponse<RetailerResponse>> onboardRetailer(
            @RequestParam(required = false) UUID distributorId,
            @Valid @RequestBody OnboardRetailerRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.<RetailerResponse>builder()
                .data(retailerService.onboardRetailer(distributorId, request))
                .message("Retailer onboarded successfully")
                .build());
    }

    @PutMapping("/{retailerId}")
    @Operation(summary = "Update retailer plan, station allowance, or credit limit")
    public ResponseEntity<ApiResponse<RetailerResponse>> updateRetailer(
            @RequestParam(required = false) UUID distributorId,
            @PathVariable UUID retailerId,
            @RequestBody OnboardRetailerRequest request) {
        return ResponseEntity.ok(ApiResponse.<RetailerResponse>builder()
                .data(retailerService.updateRetailer(distributorId, retailerId, request))
                .message("Retailer updated successfully")
                .build());
    }

    @GetMapping("/{retailerId}/refills")
    @Operation(summary = "View refill orders for a specific retailer")
    public ResponseEntity<ApiResponse<List<RefillOrderResponse>>> getRetailerRefills(
            @RequestParam(required = false) UUID distributorId,
            @PathVariable UUID retailerId) {
        return ResponseEntity.ok(ApiResponse.<List<RefillOrderResponse>>builder()
                .data(retailerService.getRetailerRefills(distributorId, retailerId))
                .message("Retailer refills fetched successfully")
                .build());
    }
}

