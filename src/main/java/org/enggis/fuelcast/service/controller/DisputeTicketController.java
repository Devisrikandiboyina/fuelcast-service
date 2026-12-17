package org.enggis.fuelcast.service.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.enggis.fuelcast.service.dto.request.CreateDisputeRequest;
import org.enggis.fuelcast.service.dto.request.ResolveDisputeRequest;
import org.enggis.fuelcast.service.dto.response.ApiResponse;
import org.enggis.fuelcast.service.dto.response.DisputeDashboardResponse;
import org.enggis.fuelcast.service.dto.response.DisputeTicketResponse;
import org.enggis.fuelcast.service.enums.DisputeCategory;
import org.enggis.fuelcast.service.enums.DisputeStatus;
import org.enggis.fuelcast.service.service.DisputeTicketService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

@RestController
@RequestMapping("/distributor/disputes")
@RequiredArgsConstructor
@PreAuthorize("hasAnyRole('ADMIN', 'DISTRIBUTOR')")
@Tag(name = "Retailer Assistance & Disputes", description = "Dispute tickets, justifications & credit compensation")
public class DisputeTicketController {

    private final DisputeTicketService disputeTicketService;

    @GetMapping
    @Operation(summary = "Get dispute KPIs and filtered dispute tickets")
    public ResponseEntity<ApiResponse<DisputeDashboardResponse>> getDisputes(
            @RequestParam(required = false) UUID distributorId,
            @RequestParam(required = false) DisputeCategory category,
            @RequestParam(required = false) DisputeStatus status,
            @RequestParam(required = false) String search) {
        return ResponseEntity.ok(ApiResponse.<DisputeDashboardResponse>builder()
                .data(disputeTicketService.getDisputes(distributorId, category, status, search))
                .message("Dispute tickets fetched successfully")
                .build());
    }

    @PostMapping
    @Operation(summary = "Create a new dispute ticket")
    public ResponseEntity<ApiResponse<DisputeTicketResponse>> createDispute(
            @RequestParam(required = false) UUID distributorId,
            @Valid @RequestBody CreateDisputeRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.<DisputeTicketResponse>builder()
                .data(disputeTicketService.createDispute(distributorId, request))
                .message("Dispute ticket created successfully")
                .build());
    }

    @PostMapping("/{ticketId}/resolve")
    @Operation(summary = "Submit official justification and resolve dispute ticket")
    public ResponseEntity<ApiResponse<DisputeTicketResponse>> resolveDispute(
            @RequestParam(required = false) UUID distributorId,
            @PathVariable UUID ticketId,
            @Valid @RequestBody ResolveDisputeRequest request) {
        return ResponseEntity.ok(ApiResponse.<DisputeTicketResponse>builder()
                .data(disputeTicketService.resolveDispute(distributorId, ticketId, request))
                .message("Dispute ticket resolved successfully")
                .build());
    }
}

