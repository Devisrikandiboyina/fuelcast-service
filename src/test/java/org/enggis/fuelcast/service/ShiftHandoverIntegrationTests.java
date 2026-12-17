package org.enggis.fuelcast.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.enggis.fuelcast.service.constants.AppConstants;
import org.enggis.fuelcast.service.entity.*;
import org.enggis.fuelcast.service.enums.LedgerMovementType;
import org.enggis.fuelcast.service.repository.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class ShiftHandoverIntegrationTests {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private RoleRepository roleRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private UserAuthRepository userAuthRepository;

    @Autowired
    private DistributorRepository distributorRepository;

    @Autowired
    private FuelTankRepository fuelTankRepository;

    @Autowired
    private InventoryLedgerEntryRepository ledgerRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    private String distributorToken;

    @BeforeEach
    void setupDistributor() throws Exception {
        String email = "handover.dist@krishnapetroleum.in";
        if (userAuthRepository.findByUserNameAndTenantIdAndIsDeletedFalse(email, AppConstants.DEFAULT_TENANT_ID).isEmpty()) {
            RoleEntity distRole = roleRepository
                    .findByNameIgnoreCaseAndTenantIdAndIsDeletedFalse(AppConstants.ROLE_DISTRIBUTOR, AppConstants.DEFAULT_TENANT_ID)
                    .orElseThrow();

            DistributorEntity distributor = distributorRepository.save(DistributorEntity.builder()
                    .name("Handover Logistics")
                    .code("HND-DIST-01")
                    .region("Vijayawada, AP")
                    .contactPerson("Prakash Rao")
                    .phoneNumber("+91 98480 22222")
                    .email(email)
                    .isActive(true)
                    .tenantId(AppConstants.DEFAULT_TENANT_ID)
                    .build());

            UserEntity user = userRepository.save(UserEntity.builder()
                    .firstName("Prakash")
                    .lastName("Rao")
                    .email(email)
                    .phoneNumber("+91 98480 22222")
                    .role(distRole)
                    .distributorId(distributor.getId())
                    .isActive(true)
                    .tenantId(AppConstants.DEFAULT_TENANT_ID)
                    .build());

            distributor.setOwnerUserId(user.getId());
            distributorRepository.save(distributor);

            userAuthRepository.save(UserAuthEntity.builder()
                    .userName(email)
                    .firstName("Prakash")
                    .lastName("Rao")
                    .encodedPassword(passwordEncoder.encode("FuelCast@2026"))
                    .user(user)
                    .roleEntity(distRole)
                    .isActivated(true)
                    .isActive(true)
                    .tenantId(AppConstants.DEFAULT_TENANT_ID)
                    .build());
        }

        MvcResult loginResult = mockMvc.perform(post("/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "userName": "handover.dist@krishnapetroleum.in",
                                  "password": "FuelCast@2026"
                                }
                                """))
                .andExpect(status().isOk())
                .andReturn();

        this.distributorToken = objectMapper.readTree(loginResult.getResponse().getContentAsString())
                .get("data").get("accessToken").asText();
    }

    @Test
    void testCleanHandoverDualConfirmationAndNoDuplicateDeduction() throws Exception {
        // Setup retailer, station, tank (10,000 L), 2 nozzles, 2 staff, Morning & Evening shifts
        String retailerId = onboardRetailer("Clean Handover Fuels", "clean.retailer@fuels.in");
        String retailerToken = login("clean.retailer@fuels.in", "Retailer@2026");

        JsonNode station = createStation(retailerToken, retailerId, "Clean Fuels Station", "FC-HND-01", 10000);
        String stationId = station.get("id").asText();
        String tankId = station.get("tanks").get(0).get("id").asText();

        String point1Id = createPoint(retailerToken, stationId, tankId, "P1", "Nozzle 1", 10000);
        String point2Id = createPoint(retailerToken, stationId, tankId, "P2", "Nozzle 2", 20000);

        String staff1Id = onboardStaff(retailerToken, stationId, "Suresh", "handover.s1@fuels.in", "EMP-H1", false, false);
        String staff2Id = onboardStaff(retailerToken, stationId, "Mahesh", "handover.s2@fuels.in", "EMP-H2", false, false);

        String staff1Token = login("handover.s1@fuels.in", "Staff@2026");
        String staff2Token = login("handover.s2@fuels.in", "Staff@2026");

        String morningCfgId = createShiftConfig(retailerToken, stationId, "Morning Shift", "MORNING", "06:00:00", "14:00:00");
        String eveningCfgId = createShiftConfig(retailerToken, stationId, "Evening Shift", "EVENING", "14:00:00", "22:00:00");

        String morningShiftId = assignShift(retailerToken, stationId, morningCfgId, staff1Id, point1Id, "2026-12-13");
        String eveningShiftId = assignShift(retailerToken, stationId, eveningCfgId, staff2Id, point1Id, "2026-12-13");

        String morningP2ShiftId = assignShift(retailerToken, stationId, morningCfgId, staff1Id, point2Id, "2026-12-13");
        String eveningP2ShiftId = assignShift(retailerToken, stationId, eveningCfgId, staff2Id, point2Id, "2026-12-13");

        // Morning shift captures opening readings for both nozzles (P1: 10000, P2: 20000)
        String p1OpenId = captureOpening(staff1Token, morningShiftId, point1Id, 10000, "/uploads/m-p1-open.jpg");
        captureOpening(staff1Token, morningP2ShiftId, point2Id, 20000, "/uploads/m-p2-open.jpg");

        // P1 already closed via /staff/readings/closing (10000 -> 10500 = 500 L) before handover
        captureClosing(staff1Token, p1OpenId, 10500, "/uploads/m-p1-close.jpg");

        // 1. Initiate handover for P1, outgoing submits matching OCR closing (no duplicate deduction!), incoming submits opening
        MvcResult initP1 = mockMvc.perform(post("/staff/handovers")
                        .header("Authorization", "Bearer " + staff1Token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "outgoingShiftAssignmentId": "%s",
                                  "incomingShiftAssignmentId": "%s",
                                  "dispensingPointId": "%s",
                                  "notes": "Morning to Evening P1"
                                }
                                """.formatted(morningShiftId, eveningShiftId, point1Id)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.status").value("PENDING"))
                .andExpect(jsonPath("$.data.overnightHandover").value(false))
                .andReturn();
        String handoverP1Id = objectMapper.readTree(initP1.getResponse().getContentAsString()).get("data").get("id").asText();

        // Outgoing submits via handover OCR (matches already-closed 10500 L)
        mockMvc.perform(post("/staff/handovers/" + handoverP1Id + "/outgoing-reading")
                        .header("Authorization", "Bearer " + staff1Token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "ocrDetectedValue": 10500,
                                  "closingTotalizerLiters": 10500,
                                  "imageUrl": "/uploads/h-p1-out.jpg",
                                  "confirm": true
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("PENDING"))
                .andExpect(jsonPath("$.data.outgoingConfirmed").value(true))
                .andExpect(jsonPath("$.data.outgoingImageUrl").value("/uploads/h-p1-out.jpg"));

        // Incoming staff independently submits OCR opening reading (10500 L) WITHOUT confirming yet -> stays PENDING
        mockMvc.perform(post("/staff/handovers/" + handoverP1Id + "/incoming-reading")
                        .header("Authorization", "Bearer " + staff2Token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "ocrDetectedValue": 10500,
                                  "openingTotalizerLiters": 10500,
                                  "imageUrl": "/uploads/h-p1-in.jpg",
                                  "confirm": false
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("PENDING"))
                .andExpect(jsonPath("$.data.incomingConfirmed").value(false))
                .andExpect(jsonPath("$.data.discrepancyLiters").value(0));

        // Incoming staff confirms -> both match and both confirmed -> COMPLETED
        mockMvc.perform(post("/staff/handovers/" + handoverP1Id + "/confirm")
                        .header("Authorization", "Bearer " + staff2Token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("COMPLETED"))
                .andExpect(jsonPath("$.data.incomingConfirmed").value(true))
                .andExpect(jsonPath("$.data.completedAt").isNotEmpty());

        // 2. Nozzle P2: direct handover endpoints without prior /readings/closing -> deducts 300 L once
        mockMvc.perform(post("/staff/handovers/outgoing-reading")
                        .header("Authorization", "Bearer " + staff1Token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "outgoingShiftAssignmentId": "%s",
                                  "incomingShiftAssignmentId": "%s",
                                  "dispensingPointId": "%s",
                                  "ocrDetectedValue": 20300,
                                  "closingTotalizerLiters": 20300,
                                  "imageUrl": "/uploads/h-p2-out.jpg",
                                  "confirm": true
                                }
                                """.formatted(morningP2ShiftId, eveningP2ShiftId, point2Id)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("PENDING"));

        mockMvc.perform(post("/staff/handovers/incoming-reading")
                        .header("Authorization", "Bearer " + staff2Token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "outgoingShiftAssignmentId": "%s",
                                  "incomingShiftAssignmentId": "%s",
                                  "dispensingPointId": "%s",
                                  "ocrDetectedValue": 20300,
                                  "openingTotalizerLiters": 20300,
                                  "imageUrl": "/uploads/h-p2-in.jpg",
                                  "confirm": true
                                }
                                """.formatted(morningP2ShiftId, eveningP2ShiftId, point2Id)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("COMPLETED"));

        // Verify shared tank deducted ONLY once per nozzle: 10000 - 500 - 300 = 9200 L
        FuelTankEntity tank = fuelTankRepository.findById(UUID.fromString(tankId)).orElseThrow();
        assertThat(tank.getCurrentVolumeLiters()).isEqualByComparingTo("9200.00");

        List<InventoryLedgerEntryEntity> shiftEntries = ledgerRepository
                .findAllByTankIdAndTenantIdAndIsDeletedFalseOrderByOccurredAtDesc(tank.getId(), AppConstants.DEFAULT_TENANT_ID)
                .stream().filter(e -> e.getMovementType() == LedgerMovementType.SHIFT_CONSUMPTION).toList();
        assertThat(shiftEntries).hasSize(2);

        // Staff my-handovers returns both P1 and P2 handovers
        mockMvc.perform(get("/staff/handovers/my-handovers")
                        .header("Authorization", "Bearer " + staff2Token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.length()").value(2));
    }

    @Test
    void testOvernightHandoverDiscrepancyBlocksDailySalesUntilCorrectionResolved() throws Exception {
        String retailerId = onboardRetailer("Overnight Fuels", "overnight.retailer@fuels.in");
        String retailerToken = login("overnight.retailer@fuels.in", "Retailer@2026");

        JsonNode station = createStation(retailerToken, retailerId, "Overnight Highway Station", "FC-OVN-01", 15000);
        String stationId = station.get("id").asText();
        String tankId = station.get("tanks").get(0).get("id").asText();
        String point1Id = createPoint(retailerToken, stationId, tankId, "N1", "Diesel Nozzle 1", 30000);

        // Staff 1 (outgoing night), Staff 2 (incoming morning), Staff 3 (Bunk Manager with READING_CORRECTION:APPROVE)
        String nightStaffId = onboardStaff(retailerToken, stationId, "Kiran", "ovn.night@fuels.in", "EMP-O1", false, false);
        String morningStaffId = onboardStaff(retailerToken, stationId, "Vijay", "ovn.morning@fuels.in", "EMP-O2", false, false);
        onboardStaff(retailerToken, stationId, "Anand", "ovn.manager@fuels.in", "EMP-BM1", true, true);

        String nightToken = login("ovn.night@fuels.in", "Staff@2026");
        String morningToken = login("ovn.morning@fuels.in", "Staff@2026");
        String managerToken = login("ovn.manager@fuels.in", "Staff@2026");

        // Configure Morning (06:00-14:00) and Overnight Night (22:00-06:00)
        String morningCfgId = createShiftConfig(retailerToken, stationId, "Morning Shift", "MORNING", "06:00:00", "14:00:00");
        String nightCfgId = createShiftConfig(retailerToken, stationId, "Night Shift", "NIGHT", "22:00:00", "06:00:00");

        // Day 1 (2026-12-13): Morning shift completes normally (30000 -> 30400 = 400 L), Night shift runs 22:00 to 06:00 on 2026-12-14
        String day1MorningId = assignShift(retailerToken, stationId, morningCfgId, morningStaffId, point1Id, "2026-12-13");
        String day1NightId = assignShift(retailerToken, stationId, nightCfgId, nightStaffId, point1Id, "2026-12-13");
        String day2MorningId = assignShift(retailerToken, stationId, morningCfgId, morningStaffId, point1Id, "2026-12-14");

        // Day 1 Morning completes (400 L)
        String d1mReading = captureOpening(morningToken, day1MorningId, point1Id, 30000, "/uploads/d1m-open.jpg");
        captureClosing(morningToken, d1mReading, 30400, "/uploads/d1m-close.jpg");
        mockMvc.perform(post("/staff/shifts/" + day1MorningId + "/clock-out")
                        .header("Authorization", "Bearer " + retailerToken))
                .andExpect(status().isOk());

        // Day 1 Night opens at 30400 L, and submits handover closing OCR as 30900 L (500 L) -> tank = 15000 - 400 - 500 = 14100 L
        captureOpening(nightToken, day1NightId, point1Id, 30400, "/uploads/d1n-open.jpg");

        MvcResult outRes = mockMvc.perform(post("/staff/handovers/outgoing-reading")
                        .header("Authorization", "Bearer " + nightToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "outgoingShiftAssignmentId": "%s",
                                  "incomingShiftAssignmentId": "%s",
                                  "dispensingPointId": "%s",
                                  "ocrDetectedValue": 30900,
                                  "closingTotalizerLiters": 30900,
                                  "imageUrl": "/uploads/d1n-close-ocr.jpg",
                                  "confirm": true
                                }
                                """.formatted(day1NightId, day2MorningId, point1Id)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.overnightHandover").value(true))
                .andExpect(jsonPath("$.data.outgoingBusinessDate").value("2026-12-13"))
                .andExpect(jsonPath("$.data.incomingBusinessDate").value("2026-12-14"))
                .andExpect(jsonPath("$.data.status").value("PENDING"))
                .andReturn();
        String handoverId = objectMapper.readTree(outRes.getResponse().getContentAsString()).get("data").get("id").asText();
        String nightReadingId = objectMapper.readTree(outRes.getResponse().getContentAsString()).get("data").get("outgoingReadingId").asText();

        // Day 2 Morning independently submits OCR opening as 30950 L -> MISMATCH (+50 L) -> DISCREPANCY!
        mockMvc.perform(post("/staff/handovers/" + handoverId + "/incoming-reading")
                        .header("Authorization", "Bearer " + morningToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "ocrDetectedValue": 30950,
                                  "openingTotalizerLiters": 30950,
                                  "imageUrl": "/uploads/d2m-open-ocr.jpg",
                                  "confirm": true
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("DISCREPANCY"))
                .andExpect(jsonPath("$.data.discrepancyLiters").value(50))
                .andExpect(jsonPath("$.data.alertId").isNotEmpty());

        // Night staff clocks out -> all shifts for 2026-12-13 are COMPLETED, YET daily sales MUST stay PROVISIONAL!
        mockMvc.perform(post("/staff/shifts/" + day1NightId + "/clock-out")
                        .header("Authorization", "Bearer " + retailerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("COMPLETED"));

        mockMvc.perform(get("/retailer/stations/" + stationId + "/daily-sales")
                        .param("date", "2026-12-13")
                        .header("Authorization", "Bearer " + retailerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("PROVISIONAL"))
                .andExpect(jsonPath("$.data.finalizationBlocked").value(true))
                .andExpect(jsonPath("$.data.unresolvedDiscrepancyCount").value(1));

        // Both affected dates (2026-12-13 and 2026-12-14) cannot finalize while discrepancy is unresolved
        mockMvc.perform(post("/retailer/stations/" + stationId + "/daily-sales/finalize")
                        .param("date", "2026-12-13")
                        .header("Authorization", "Bearer " + retailerToken))
                .andExpect(status().isBadRequest());

        mockMvc.perform(post("/retailer/stations/" + stationId + "/daily-sales/finalize")
                        .param("date", "2026-12-14")
                        .header("Authorization", "Bearer " + retailerToken))
                .andExpect(status().isBadRequest());

        // Direct resolve attempt before correcting readings must fail
        mockMvc.perform(post("/retailer/handovers/" + handoverId + "/resolve")
                        .header("Authorization", "Bearer " + managerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"resolutionNotes": "Trying to bypass correction"}
                                """))
                .andExpect(status().isBadRequest());

        // Night staff requests correction on night closing reading (30900 -> 30950) using existing edit workflow
        MvcResult corrRes = mockMvc.perform(post("/staff/readings/" + nightReadingId + "/correction-request")
                        .header("Authorization", "Bearer " + nightToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "proposedOpeningLiters": 30400,
                                  "proposedClosingLiters": 30950,
                                  "reason": "OCR missed last digit 5 on night closing photo",
                                  "evidenceImageUrl": "/uploads/d1n-close-zoom.jpg"
                                }
                                """))
                .andExpect(status().isCreated())
                .andReturn();
        String correctionId = objectMapper.readTree(corrRes.getResponse().getContentAsString()).get("data").get("id").asText();

        // Authorized Bunk Manager approves the correction request
        mockMvc.perform(post("/retailer/corrections/" + correctionId + "/review")
                        .header("Authorization", "Bearer " + managerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"approved": true, "reviewNotes": "Verified zoomed night meter photo"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("APPROVED"));

        // Night staff applies approved revision -> handover resolves to RESOLVED, +50 L compensating deduction (14050 L), 2026-12-13 finalizes!
        mockMvc.perform(put("/staff/readings/" + nightReadingId)
                        .header("Authorization", "Bearer " + nightToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "correctedOpeningLiters": 30400,
                                  "correctedClosingLiters": 30950
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.consumedLiters").value(550));

        // Verify handover is RESOLVED and manager can add resolution notes
        mockMvc.perform(get("/retailer/handovers/" + handoverId)
                        .header("Authorization", "Bearer " + managerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("RESOLVED"))
                .andExpect(jsonPath("$.data.discrepancyLiters").value(0));

        mockMvc.perform(post("/retailer/handovers/" + handoverId + "/resolve")
                        .header("Authorization", "Bearer " + managerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"resolutionNotes": "Confirmed matching 30950 L after approved correction"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("RESOLVED"));

        // Verify tank volume adjusted accurately once without duplicate deduction: 15000 - 400 - 550 = 14050 L
        FuelTankEntity tank = fuelTankRepository.findById(UUID.fromString(tankId)).orElseThrow();
        assertThat(tank.getCurrentVolumeLiters()).isEqualByComparingTo("14050.00");

        // Verify 2026-12-13 Daily Sales is now FINALIZED with total = 400 + 550 = 950 L
        mockMvc.perform(get("/retailer/stations/" + stationId + "/daily-sales")
                        .param("date", "2026-12-13")
                        .header("Authorization", "Bearer " + retailerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("FINALIZED"))
                .andExpect(jsonPath("$.data.finalizationBlocked").value(false))
                .andExpect(jsonPath("$.data.unresolvedDiscrepancyCount").value(0))
                .andExpect(jsonPath("$.data.totalSalesLiters").value(950));

        // Verify station handovers query filters (overnightOnly, status, date, point)
        mockMvc.perform(get("/retailer/stations/" + stationId + "/handovers")
                        .param("status", "RESOLVED")
                        .param("overnightOnly", "true")
                        .param("date", "2026-12-14")
                        .param("dispensingPointId", point1Id)
                        .header("Authorization", "Bearer " + retailerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.length()").value(1))
                .andExpect(jsonPath("$.data[0].id").value(handoverId));
    }

    @Test
    void testIncomingReadingCorrectionAndBunkManagerPermissionCheck() throws Exception {
        String retailerId = onboardRetailer("Incoming Fix Fuels", "infix.retailer@fuels.in");
        String retailerToken = login("infix.retailer@fuels.in", "Retailer@2026");

        JsonNode station = createStation(retailerToken, retailerId, "Incoming Fix Station", "FC-INFIX-01", 8000);
        String stationId = station.get("id").asText();
        String tankId = station.get("tanks").get(0).get("id").asText();
        String pointId = createPoint(retailerToken, stationId, tankId, "P1", "Pump 1", 12000);

        String outStaffId = onboardStaff(retailerToken, stationId, "Ram", "infix.out@fuels.in", "EMP-IF1", false, false);
        String inStaffId = onboardStaff(retailerToken, stationId, "Laxman", "infix.in@fuels.in", "EMP-IF2", false, false);
        // Bunk manager WITHOUT explicit READING_CORRECTION:APPROVE permission
        onboardStaff(retailerToken, stationId, "Babu", "infix.bm@fuels.in", "EMP-IFBM", true, false);

        String outToken = login("infix.out@fuels.in", "Staff@2026");
        String inToken = login("infix.in@fuels.in", "Staff@2026");
        String unauthBmToken = login("infix.bm@fuels.in", "Staff@2026");

        String morningCfgId = createShiftConfig(retailerToken, stationId, "Morning", "MORNING", "06:00:00", "14:00:00");
        String eveningCfgId = createShiftConfig(retailerToken, stationId, "Evening", "EVENING", "14:00:00", "22:00:00");

        String morningShiftId = assignShift(retailerToken, stationId, morningCfgId, outStaffId, pointId, "2026-12-13");
        String eveningShiftId = assignShift(retailerToken, stationId, eveningCfgId, inStaffId, pointId, "2026-12-13");

        // Morning opens 12000, hands over closing 12200 (200 L consumed -> tank 7800 L)
        captureOpening(outToken, morningShiftId, pointId, 12000, "/uploads/if-m-open.jpg");
        mockMvc.perform(post("/staff/handovers/outgoing-reading")
                        .header("Authorization", "Bearer " + outToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "outgoingShiftAssignmentId": "%s",
                                  "incomingShiftAssignmentId": "%s",
                                  "dispensingPointId": "%s",
                                  "ocrDetectedValue": 12200,
                                  "closingTotalizerLiters": 12200,
                                  "imageUrl": "/uploads/if-m-close.jpg",
                                  "confirm": true
                                }
                                """.formatted(morningShiftId, eveningShiftId, pointId)))
                .andExpect(status().isOk());

        // Evening independently captures wrong OCR opening 12240 -> DISCREPANCY
        MvcResult inRes = mockMvc.perform(post("/staff/handovers/incoming-reading")
                        .header("Authorization", "Bearer " + inToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "outgoingShiftAssignmentId": "%s",
                                  "incomingShiftAssignmentId": "%s",
                                  "dispensingPointId": "%s",
                                  "ocrDetectedValue": 12240,
                                  "openingTotalizerLiters": 12240,
                                  "imageUrl": "/uploads/if-e-open.jpg",
                                  "confirm": true
                                }
                                """.formatted(morningShiftId, eveningShiftId, pointId)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("DISCREPANCY"))
                .andReturn();
        String handoverId = objectMapper.readTree(inRes.getResponse().getContentAsString()).get("data").get("id").asText();
        String incomingReadingId = objectMapper.readTree(inRes.getResponse().getContentAsString()).get("data").get("incomingReadingId").asText();

        // Bunk Manager without READING_CORRECTION:APPROVE gets 403 on resolve
        mockMvc.perform(post("/retailer/handovers/" + handoverId + "/resolve")
                        .header("Authorization", "Bearer " + unauthBmToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isForbidden());

        // Incoming staff submits correction request (12240 -> 12200), Retailer approves, Incoming applies revision
        MvcResult corrRes = mockMvc.perform(post("/staff/readings/" + incomingReadingId + "/correction-request")
                        .header("Authorization", "Bearer " + inToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "proposedOpeningLiters": 12200,
                                  "reason": "Glare caused OCR to read 0 as 4",
                                  "evidenceImageUrl": "/uploads/if-e-open-clear.jpg"
                                }
                                """))
                .andExpect(status().isCreated())
                .andReturn();
        String correctionId = objectMapper.readTree(corrRes.getResponse().getContentAsString()).get("data").get("id").asText();

        mockMvc.perform(post("/retailer/corrections/" + correctionId + "/review")
                        .header("Authorization", "Bearer " + retailerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"approved": true, "reviewNotes": "Approved incoming correction"}
                                """))
                .andExpect(status().isOk());

        mockMvc.perform(put("/staff/readings/" + incomingReadingId)
                        .header("Authorization", "Bearer " + inToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"correctedOpeningLiters": 12200}
                                """))
                .andExpect(status().isOk());

        // Handover is now RESOLVED, and tank remains exactly 7800 L (no adjustment since incoming wasn't closed)
        mockMvc.perform(get("/staff/handovers/" + handoverId)
                        .header("Authorization", "Bearer " + inToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("RESOLVED"))
                .andExpect(jsonPath("$.data.discrepancyLiters").value(0));

        // Incoming shift later closes at 12350 (150 L consumed -> tank 7800 - 150 = 7650 L, status CLOSED_LOCKED)
        mockMvc.perform(post("/staff/readings/closing")
                        .header("Authorization", "Bearer " + inToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "readingId": "%s",
                                  "ocrDetectedValue": 12350,
                                  "closingTotalizerLiters": 12350,
                                  "imageUrl": "/uploads/if-e-close.jpg"
                                }
                                """.formatted(incomingReadingId)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.consumedLiters").value(150))
                .andExpect(jsonPath("$.data.status").value("CLOSED_LOCKED"));

        FuelTankEntity tank = fuelTankRepository.findById(UUID.fromString(tankId)).orElseThrow();
        assertThat(tank.getCurrentVolumeLiters()).isEqualByComparingTo("7650.00");
    }

    private String onboardRetailer(String businessName, String email) throws Exception {
        MvcResult res = mockMvc.perform(post("/distributor/retailers")
                        .header("Authorization", "Bearer " + distributorToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "ownerName": "Owner %s",
                                  "businessName": "%s",
                                  "email": "%s",
                                  "subscriptionPlan": "GOLD",
                                  "initialPassword": "Retailer@2026"
                                }
                                """.formatted(businessName, businessName, email)))
                .andExpect(status().isCreated())
                .andReturn();
        return objectMapper.readTree(res.getResponse().getContentAsString()).get("data").get("id").asText();
    }

    private String login(String userName, String password) throws Exception {
        MvcResult res = mockMvc.perform(post("/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"userName": "%s", "password": "%s"}
                                """.formatted(userName, password)))
                .andExpect(status().isOk())
                .andReturn();
        return objectMapper.readTree(res.getResponse().getContentAsString()).get("data").get("accessToken").asText();
    }

    private JsonNode createStation(String retailerToken, String retailerId, String name, String code, double initialVol)
            throws Exception {
        MvcResult res = mockMvc.perform(post("/retailer/stations")
                        .header("Authorization", "Bearer " + retailerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "retailerId": "%s",
                                  "name": "%s",
                                  "stationCode": "%s",
                                  "city": "Vijayawada",
                                  "tanks": [
                                    {
                                      "tankName": "Main Tank",
                                      "fuelType": "DIESEL",
                                      "currentVolumeLiters": %s,
                                      "capacityLiters": 25000,
                                      "minSafeBufferLiters": 2000,
                                      "avgDailySalesLiters": 1500
                                    }
                                  ]
                                }
                                """.formatted(retailerId, name, code, BigDecimal.valueOf(initialVol))))
                .andExpect(status().isCreated())
                .andReturn();
        return objectMapper.readTree(res.getResponse().getContentAsString()).get("data");
    }

    private String createPoint(String retailerToken, String stationId, String tankId, String code, String name, double totalizer)
            throws Exception {
        MvcResult res = mockMvc.perform(post("/retailer/stations/" + stationId + "/dispensing-points")
                        .header("Authorization", "Bearer " + retailerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "tankId": "%s",
                                  "pointCode": "%s",
                                  "name": "%s",
                                  "initialTotalizerLiters": %s
                                }
                                """.formatted(tankId, code, name, BigDecimal.valueOf(totalizer))))
                .andExpect(status().isCreated())
                .andReturn();
        return objectMapper.readTree(res.getResponse().getContentAsString()).get("data").get("id").asText();
    }

    private String onboardStaff(
            String retailerToken, String stationId, String firstName, String email, String empCode,
            boolean isBunkManager, boolean grantApproval) throws Exception {
        MvcResult res = mockMvc.perform(post("/retailer/staff")
                        .header("Authorization", "Bearer " + retailerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "stationId": "%s",
                                  "firstName": "%s",
                                  "email": "%s",
                                  "employeeCode": "%s",
                                  "isBunkManager": %s,
                                  "grantCorrectionApproval": %s,
                                  "initialPassword": "Staff@2026"
                                }
                                """.formatted(stationId, firstName, email, empCode, isBunkManager, grantApproval)))
                .andExpect(status().isCreated())
                .andReturn();
        return objectMapper.readTree(res.getResponse().getContentAsString()).get("data").get("id").asText();
    }

    private String createShiftConfig(
            String retailerToken, String stationId, String name, String shiftType, String startTime, String endTime)
            throws Exception {
        MvcResult res = mockMvc.perform(post("/retailer/stations/" + stationId + "/shifts/configs")
                        .header("Authorization", "Bearer " + retailerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "name": "%s",
                                  "shiftType": "%s",
                                  "startTime": "%s",
                                  "endTime": "%s"
                                }
                                """.formatted(name, shiftType, startTime, endTime)))
                .andExpect(status().isCreated())
                .andReturn();
        return objectMapper.readTree(res.getResponse().getContentAsString()).get("data").get("id").asText();
    }

    private String assignShift(
            String retailerToken, String stationId, String shiftConfigId, String staffProfileId, String pointId, String date)
            throws Exception {
        MvcResult res = mockMvc.perform(post("/retailer/shifts/assignments")
                        .header("Authorization", "Bearer " + retailerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "stationId": "%s",
                                  "shiftConfigId": "%s",
                                  "staffProfileId": "%s",
                                  "dispensingPointId": "%s",
                                  "shiftDate": "%s"
                                }
                                """.formatted(stationId, shiftConfigId, staffProfileId, pointId, date)))
                .andExpect(status().isCreated())
                .andReturn();
        return objectMapper.readTree(res.getResponse().getContentAsString()).get("data").get("id").asText();
    }

    private String captureOpening(String staffToken, String shiftId, String pointId, double liters, String imageUrl)
            throws Exception {
        MvcResult res = mockMvc.perform(post("/staff/readings/opening")
                        .header("Authorization", "Bearer " + staffToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "shiftAssignmentId": "%s",
                                  "dispensingPointId": "%s",
                                  "ocrDetectedValue": %s,
                                  "openingTotalizerLiters": %s,
                                  "imageUrl": "%s"
                                }
                                """.formatted(shiftId, pointId, BigDecimal.valueOf(liters), BigDecimal.valueOf(liters), imageUrl)))
                .andExpect(status().isCreated())
                .andReturn();
        return objectMapper.readTree(res.getResponse().getContentAsString()).get("data").get("id").asText();
    }

    private void captureClosing(String staffToken, String readingId, double liters, String imageUrl) throws Exception {
        mockMvc.perform(post("/staff/readings/closing")
                        .header("Authorization", "Bearer " + staffToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "readingId": "%s",
                                  "ocrDetectedValue": %s,
                                  "closingTotalizerLiters": %s,
                                  "imageUrl": "%s"
                                }
                                """.formatted(readingId, BigDecimal.valueOf(liters), BigDecimal.valueOf(liters), imageUrl)))
                .andExpect(status().isOk());
    }
}

