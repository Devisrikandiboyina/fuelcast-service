package org.enggis.fuelcast.service.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.enggis.fuelcast.service.dto.response.ApiResponse;
import org.enggis.fuelcast.service.dto.response.ApplicationLogResponse;
import org.enggis.fuelcast.service.dto.response.PagedResponse;
import org.enggis.fuelcast.service.service.ApplicationLogService;
import org.springframework.data.domain.Page;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/logs")
@RequiredArgsConstructor
@Tag(name = "Audit Logs", description = "Application audit log retrieval")
public class ApplicationLogController {

    private final ApplicationLogService applicationLogService;

    @GetMapping
    @PreAuthorize("hasAnyRole('ADMIN', 'DISTRIBUTOR') or hasAuthority('LOGS:READ')")
    @Operation(summary = "Fetch audit logs")
    public ResponseEntity<ApiResponse<PagedResponse<ApplicationLogResponse>>> getLogs(
            @RequestParam(required = false) String module,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "25") int size) {
        Page<ApplicationLogResponse> result = applicationLogService.getLogs(module, page, size);
        PagedResponse<ApplicationLogResponse> paged = new PagedResponse<>(
                result.getContent(), result.getNumber(), result.getSize(),
                result.getTotalElements(), result.getTotalPages(), result.isLast());
        return ResponseEntity.ok(ApiResponse.<PagedResponse<ApplicationLogResponse>>builder()
                .data(paged)
                .message("Audit logs fetched successfully")
                .build());
    }
}

