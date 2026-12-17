package org.enggis.fuelcast.service.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.enggis.fuelcast.service.dto.request.ExtractMeterRequest;
import org.enggis.fuelcast.service.dto.request.SelectReadingRequest;
import org.enggis.fuelcast.service.dto.request.FuelTestingRequest;
import org.enggis.fuelcast.service.dto.request.ManualDipRequest;
import org.enggis.fuelcast.service.dto.request.PaymentCollectionRequest;
import org.enggis.fuelcast.service.dto.request.SubmitHandoverRequest;
import org.enggis.fuelcast.service.dto.request.VerifyHandoverRequest;
import org.enggis.fuelcast.service.dto.response.ApiResponse;
import org.enggis.fuelcast.service.dto.response.DipTankResponse;
import org.enggis.fuelcast.service.dto.response.FuelTestingResponse;
import org.enggis.fuelcast.service.dto.response.MyDutyResponse;
import org.enggis.fuelcast.service.dto.response.OcrExtractionResponse;
import org.enggis.fuelcast.service.dto.response.ShiftHandoverResponse;
import org.enggis.fuelcast.service.dto.response.StaffDutyResponse;
import org.enggis.fuelcast.service.dto.response.TankDipResponse;
import org.enggis.fuelcast.service.enums.ShiftStatus;
import org.enggis.fuelcast.service.service.FuelTestingService;
import org.enggis.fuelcast.service.service.OcrService;
import org.enggis.fuelcast.service.service.ShiftClosingService;
import org.enggis.fuelcast.service.service.StaffDutyService;
import org.enggis.fuelcast.service.service.TankDipService;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

/** The staff member's own work. Every call is limited to the signed-in person's assignments. */
@RestController
@RequestMapping("/staff")
@RequiredArgsConstructor
@PreAuthorize("hasRole('STAFF')")
@Tag(name = "Staff Portal", description = "My duty, meter photos, fuel testing, tank dips, shift closing and history")
public class StaffPortalController {

    private final StaffDutyService staffDutyService;
    private final OcrService ocrService;
    private final FuelTestingService fuelTestingService;
    private final TankDipService tankDipService;
    private final ShiftClosingService shiftClosingService;

    @GetMapping("/my-duty")
    @Operation(summary = "Current or next duty with pump, nozzles, totals and handovers to verify")
    public ResponseEntity<ApiResponse<MyDutyResponse>> getMyDuty() {
        return ResponseEntity.ok(ApiResponse.<MyDutyResponse>builder()
                .data(staffDutyService.getMyDuty())
                .message("Duty fetched successfully")
                .build());
    }

    @GetMapping("/my-history")
    @Operation(summary = "Past duties of the signed-in staff member")
    public ResponseEntity<ApiResponse<List<StaffDutyResponse>>> getMyHistory(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
            @RequestParam(required = false) UUID shiftConfigId,
            @RequestParam(required = false) ShiftStatus status) {
        return ResponseEntity.ok(ApiResponse.<List<StaffDutyResponse>>builder()
                .data(staffDutyService.getMyHistory(from, to, shiftConfigId, status))
                .message("Shift history fetched successfully")
                .build());
    }

    @PostMapping("/ocr/extract-meter")
    @Operation(summary = "Read the totalizer value from an uploaded meter photo")
    public ResponseEntity<ApiResponse<OcrExtractionResponse>> extractMeter(@Valid @RequestBody ExtractMeterRequest request) {
        return ResponseEntity.ok(ApiResponse.<OcrExtractionResponse>builder()
                .data(ocrService.extract(request.getImageUrl()))
                .message("Meter photo processed")
                .build());
    }

    @PostMapping("/ocr/{extractionId}/select")
    @Operation(summary = "Choose which row of a multi-nozzle screen is meant")
    public ResponseEntity<ApiResponse<OcrExtractionResponse>> selectReading(
            @PathVariable UUID extractionId, @Valid @RequestBody SelectReadingRequest request) {
        return ResponseEntity.ok(ApiResponse.<OcrExtractionResponse>builder()
                .data(ocrService.select(extractionId, request.getReading()))
                .message("Reading selected")
                .build());
    }

    @PostMapping("/fuel-testing")
    @Operation(summary = "Log a fuel test with the meter before and after it")
    public ResponseEntity<ApiResponse<FuelTestingResponse>> logFuelTest(@Valid @RequestBody FuelTestingRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.<FuelTestingResponse>builder()
                .data(fuelTestingService.logTest(request))
                .message("Fuel test saved")
                .build());
    }

    @GetMapping("/fuel-testing/my-records")
    @Operation(summary = "Fuel tests of the signed-in staff member on one business date, today by default")
    public ResponseEntity<ApiResponse<List<FuelTestingResponse>>> getMyFuelTests(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date) {
        return ResponseEntity.ok(ApiResponse.<List<FuelTestingResponse>>builder()
                .data(fuelTestingService.getMyTests(date))
                .message("Fuel tests fetched successfully")
                .build());
    }

    @GetMapping("/dips/tanks")
    @PreAuthorize("hasRole('STAFF') and hasAuthority('TANK_DIP:CREATE')")
    @Operation(summary = "Tanks the staff member can dip")
    public ResponseEntity<ApiResponse<List<DipTankResponse>>> getDipTanks() {
        return ResponseEntity.ok(ApiResponse.<List<DipTankResponse>>builder()
                .data(tankDipService.getMyStationTanks())
                .message("Tanks fetched successfully")
                .build());
    }

    @GetMapping("/dips/mine")
    @PreAuthorize("hasRole('STAFF') and hasAuthority('TANK_DIP:CREATE')")
    @Operation(summary = "Recent dips recorded by the signed-in staff member")
    public ResponseEntity<ApiResponse<List<TankDipResponse>>> getMyDips() {
        return ResponseEntity.ok(ApiResponse.<List<TankDipResponse>>builder()
                .data(tankDipService.getMyDips())
                .message("Dips fetched successfully")
                .build());
    }

    @PostMapping("/dips/manual")
    @PreAuthorize("hasRole('STAFF') and hasAuthority('TANK_DIP:CREATE')")
    @Operation(summary = "Record a manual tank dip")
    public ResponseEntity<ApiResponse<TankDipResponse>> recordDip(@Valid @RequestBody ManualDipRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.<TankDipResponse>builder()
                .data(tankDipService.recordDip(request))
                .message("Tank dip saved")
                .build());
    }

    @PostMapping("/shifts/{assignmentId}/payments")
    @Operation(summary = "Save the cash, UPI and card collection of an open duty")
    public ResponseEntity<ApiResponse<Void>> savePayment(
            @PathVariable UUID assignmentId, @Valid @RequestBody PaymentCollectionRequest request) {
        shiftClosingService.savePayment(assignmentId, request);
        return ResponseEntity.ok(ApiResponse.<Void>builder()
                .message("Payment collection saved")
                .build());
    }

    @PostMapping("/handovers/submit")
    @Operation(summary = "Close the whole duty: readings, payment and handover together")
    public ResponseEntity<ApiResponse<Void>> submitHandover(@Valid @RequestBody SubmitHandoverRequest request) {
        shiftClosingService.submitHandover(request);
        return ResponseEntity.ok(ApiResponse.<Void>builder()
                .message("Shift handover submitted")
                .build());
    }

    @PostMapping("/handovers/{handoverId}/verify")
    @Operation(summary = "Accept a handover or report a discrepancy")
    public ResponseEntity<ApiResponse<ShiftHandoverResponse>> verifyHandover(
            @PathVariable UUID handoverId, @Valid @RequestBody VerifyHandoverRequest request) {
        return ResponseEntity.ok(ApiResponse.<ShiftHandoverResponse>builder()
                .data(shiftClosingService.verify(handoverId, request))
                .message("Handover verification saved")
                .build());
    }
}
