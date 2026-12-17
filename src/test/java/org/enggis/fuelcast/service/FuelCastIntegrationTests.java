package org.enggis.fuelcast.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.enggis.fuelcast.service.constants.AppConstants;
import org.enggis.fuelcast.service.entity.*;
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

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.greaterThanOrEqualTo;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class FuelCastIntegrationTests {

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
    private PasswordEncoder passwordEncoder;

    private String distributorToken;
    private String distributorRefreshToken;

    @BeforeEach
    void setupDistributor() throws Exception {
        String email = "anil.varma@krishnapetroleum.in";
        if (userAuthRepository.findByUserNameAndTenantIdAndIsDeletedFalse(email, AppConstants.DEFAULT_TENANT_ID).isEmpty()) {
            RoleEntity distRole = roleRepository
                    .findByNameIgnoreCaseAndTenantIdAndIsDeletedFalse(AppConstants.ROLE_DISTRIBUTOR, AppConstants.DEFAULT_TENANT_ID)
                    .orElseThrow();

            DistributorEntity distributor = distributorRepository.save(DistributorEntity.builder()
                    .name("Krishna Petroleum Logistics")
                    .code("KPL-VJA")
                    .region("Vijayawada, AP")
                    .contactPerson("Anil Varma")
                    .phoneNumber("+91 98480 00001")
                    .email(email)
                    .isActive(true)
                    .tenantId(AppConstants.DEFAULT_TENANT_ID)
                    .build());

            UserEntity user = userRepository.save(UserEntity.builder()
                    .firstName("Anil")
                    .lastName("Varma")
                    .email(email)
                    .phoneNumber("+91 98480 00001")
                    .role(distRole)
                    .distributorId(distributor.getId())
                    .isActive(true)
                    .tenantId(AppConstants.DEFAULT_TENANT_ID)
                    .build());

            distributor.setOwnerUserId(user.getId());
            distributorRepository.save(distributor);

            userAuthRepository.save(UserAuthEntity.builder()
                    .userName(email)
                    .firstName("Anil")
                    .lastName("Varma")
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
                                  "userName": "anil.varma@krishnapetroleum.in",
                                  "password": "FuelCast@2026"
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.role").value("DISTRIBUTOR"))
                .andExpect(jsonPath("$.data.modules").isArray())
                .andReturn();

        JsonNode data = objectMapper.readTree(loginResult.getResponse().getContentAsString()).get("data");
        this.distributorToken = data.get("accessToken").asText();
        this.distributorRefreshToken = data.get("refreshToken").asText();
    }

    @Test
    void testDynamicModulesAndRefreshRotationAndReuseDetection() throws Exception {
        mockMvc.perform(get("/modules/my-modules")
                        .header("Authorization", "Bearer " + distributorToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[0].moduleKey").exists());

        MvcResult refreshResult = mockMvc.perform(post("/auth/refresh")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"refreshToken": "%s"}
                                """.formatted(distributorRefreshToken)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.accessToken").isNotEmpty())
                .andReturn();

        String newRefresh = objectMapper.readTree(refreshResult.getResponse().getContentAsString())
                .get("data").get("refreshToken").asText();
        assertThat(newRefresh).isNotEqualTo(distributorRefreshToken);

        // Reusing old refresh token must fail with 401 and revoke family
        mockMvc.perform(post("/auth/refresh")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"refreshToken": "%s"}
                                """.formatted(distributorRefreshToken)))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void testDistributorEndToEndWorkflow() throws Exception {
        // 1. Onboard Retailer
        MvcResult retailerRes = mockMvc.perform(post("/distributor/retailers")
                        .header("Authorization", "Bearer " + distributorToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "ownerName": "Ramesh Sharma",
                                  "businessName": "Sharma Fuels Enterprise",
                                  "phoneNumber": "+91 98765 43210",
                                  "email": "ramesh@sharmafuels.in",
                                  "region": "Vijayawada",
                                  "depotName": "BPCL Kondapalli Depot",
                                  "subscriptionPlan": "FREE",
                                  "creditLimit": 1500000
                                }
                                """))
                .andExpect(status().isCreated())
                .andReturn();
        String retailerId = objectMapper.readTree(retailerRes.getResponse().getContentAsString())
                .get("data").get("id").asText();

        // 2. Create Station + Tanks (with at-risk diesel tank)
        MvcResult stationRes = mockMvc.perform(post("/distributor/stations")
                        .header("Authorization", "Bearer " + distributorToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "retailerId": "%s",
                                  "name": "Sharma Fuels",
                                  "stationCode": "FC-VJA-01",
                                  "address": "Benz Circle",
                                  "city": "Vijayawada",
                                  "state": "Andhra Pradesh",
                                  "depotName": "BPCL Kondapalli Depot",
                                  "deliveryLeadDays": 2,
                                  "tanks": [
                                    {
                                      "tankName": "Main Diesel",
                                      "fuelType": "DIESEL",
                                      "currentVolumeLiters": 4200,
                                      "capacityLiters": 20000,
                                      "minSafeBufferLiters": 3000,
                                      "avgDailySalesLiters": 2000
                                    }
                                  ]
                                }
                                """.formatted(retailerId)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.overallRiskStatus").value("AT_RISK"))
                .andReturn();

        JsonNode stationData = objectMapper.readTree(stationRes.getResponse().getContentAsString()).get("data");
        String stationId = stationData.get("id").asText();
        String tankId = stationData.get("tanks").get(0).get("id").asText();

        // 3. Add Tanker
        MvcResult tankerRes = mockMvc.perform(post("/distributor/tankers")
                        .header("Authorization", "Bearer " + distributorToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "registrationNumber": "AP16 TX 2690",
                                  "totalCapacityLiters": 16000,
                                  "compartmentsLiters": [4000, 4000, 4000, 4000],
                                  "assignedDriverName": "K. Subba Rao",
                                  "assignedDriverPhone": "+91 98481 11223"
                                }
                                """))
                .andExpect(status().isCreated())
                .andReturn();
        String tankerId = objectMapper.readTree(tankerRes.getResponse().getContentAsString())
                .get("data").get("id").asText();

        // 4. Create Refill Order -> Accept -> Allocate Tanker -> Dispatch -> Decant
        MvcResult orderRes = mockMvc.perform(post("/distributor/refills")
                        .header("Authorization", "Bearer " + distributorToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "stationId": "%s",
                                  "tankId": "%s",
                                  "fuelType": "DIESEL",
                                  "requestedQuantityLiters": 12000,
                                  "urgency": "CRITICAL"
                                }
                                """.formatted(stationId, tankId)))
                .andExpect(status().isCreated())
                .andReturn();
        String orderId = objectMapper.readTree(orderRes.getResponse().getContentAsString())
                .get("data").get("id").asText();

        mockMvc.perform(post("/distributor/refills/" + orderId + "/accept")
                        .header("Authorization", "Bearer " + distributorToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("DEPOT_QUEUED"));

        mockMvc.perform(post("/distributor/refills/" + orderId + "/allocate-tanker")
                        .header("Authorization", "Bearer " + distributorToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"tankerId": "%s"}
                                """.formatted(tankerId)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("DISPATCHED"));

        mockMvc.perform(post("/distributor/refills/" + orderId + "/dispatch")
                        .header("Authorization", "Bearer " + distributorToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("IN_TRANSIT"));

        mockMvc.perform(post("/distributor/refills/" + orderId + "/decant")
                        .header("Authorization", "Bearer " + distributorToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "deliveredQuantityLiters": 11880,
                                  "challanNumber": "CHL-2026-001"
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("DELIVERED"))
                .andExpect(jsonPath("$.data.varianceLiters").value(-120));

        // 5. Verify Dashboard & Tank Balance Updated (4200 + 11880 = 16080)
        mockMvc.perform(get("/distributor/stations/" + stationId)
                        .header("Authorization", "Bearer " + distributorToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.tanks[0].currentVolumeLiters").value(16080));

        mockMvc.perform(get("/distributor/dashboard")
                        .header("Authorization", "Bearer " + distributorToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.totalMonitoredStations", greaterThanOrEqualTo(1)));

        // 6. Create & Resolve Dispute Ticket
        MvcResult disputeRes = mockMvc.perform(post("/distributor/disputes")
                        .header("Authorization", "Bearer " + distributorToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "stationId": "%s",
                                  "refillOrderId": "%s",
                                  "category": "SHORTAGE",
                                  "severity": "HIGH",
                                  "description": "120 L short on delivery",
                                  "retailerRequestedAction": "Credit adjustment"
                                }
                                """.formatted(stationId, orderId)))
                .andExpect(status().isCreated())
                .andReturn();
        String ticketId = objectMapper.readTree(disputeRes.getResponse().getContentAsString())
                .get("data").get("id").asText();

        mockMvc.perform(post("/distributor/disputes/" + ticketId + "/resolve")
                        .header("Authorization", "Bearer " + distributorToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "justificationNotes": "Verified dip variance; credit issued.",
                                  "creditCompensated": 10800
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("RESOLVED"));
    }

    @Test
    void testStaffOnboardingShiftsSharedTankReadingsAndControlledCorrections() throws Exception {
        // 1. Onboard Retailer with explicit password so retailer can log in
        MvcResult retailerRes = mockMvc.perform(post("/distributor/retailers")
                        .header("Authorization", "Bearer " + distributorToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "ownerName": "Venkateswara Rao",
                                  "businessName": "Krishna Fuels & Telemetry",
                                  "phoneNumber": "+91 98480 12345",
                                  "email": "kvrao@krishnafuels.com",
                                  "region": "Vijayawada",
                                  "depotName": "BPCL Kondapalli Depot",
                                  "subscriptionPlan": "GOLD",
                                  "creditLimit": 3500000,
                                  "initialPassword": "Retailer@2026"
                                }
                                """))
                .andExpect(status().isCreated())
                .andReturn();
        String retailerId = objectMapper.readTree(retailerRes.getResponse().getContentAsString())
                .get("data").get("id").asText();

        // 2. Login as Retailer
        MvcResult retailerLogin = mockMvc.perform(post("/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "userName": "kvrao@krishnafuels.com",
                                  "password": "Retailer@2026"
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.role").value("RETAILER"))
                .andReturn();
        String retailerToken = objectMapper.readTree(retailerLogin.getResponse().getContentAsString())
                .get("data").get("accessToken").asText();

        // 3. Create Station with shared 10,000 L Petrol tank (like PDF shared tank example)
        MvcResult stationRes = mockMvc.perform(post("/retailer/stations")
                        .header("Authorization", "Bearer " + retailerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "retailerId": "%s",
                                  "name": "Krishna Fuels MG Road",
                                  "stationCode": "FC-VJA-02",
                                  "address": "MG Road",
                                  "city": "Vijayawada",
                                  "state": "Andhra Pradesh",
                                  "tanks": [
                                    {
                                      "tankName": "Shared Petrol Tank",
                                      "fuelType": "PETROL",
                                      "currentVolumeLiters": 10000,
                                      "capacityLiters": 20000,
                                      "minSafeBufferLiters": 2000,
                                      "avgDailySalesLiters": 1500
                                    }
                                  ]
                                }
                                """.formatted(retailerId)))
                .andExpect(status().isCreated())
                .andReturn();
        JsonNode stData = objectMapper.readTree(stationRes.getResponse().getContentAsString()).get("data");
        String stationId = stData.get("id").asText();
        String tankId = stData.get("tanks").get(0).get("id").asText();

        // 4. Create two dispensing points drawing from the same shared Petrol tank
        MvcResult p1Res = mockMvc.perform(post("/retailer/stations/" + stationId + "/dispensing-points")
                        .header("Authorization", "Bearer " + retailerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "tankId": "%s",
                                  "pointCode": "P1",
                                  "name": "Point 1 - Petrol",
                                  "initialTotalizerLiters": 15000
                                }
                                """.formatted(tankId)))
                .andExpect(status().isCreated())
                .andReturn();
        String point1Id = objectMapper.readTree(p1Res.getResponse().getContentAsString()).get("data").get("id").asText();

        MvcResult p2Res = mockMvc.perform(post("/retailer/stations/" + stationId + "/dispensing-points")
                        .header("Authorization", "Bearer " + retailerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "tankId": "%s",
                                  "pointCode": "P2",
                                  "name": "Point 2 - Petrol",
                                  "initialTotalizerLiters": 20000
                                }
                                """.formatted(tankId)))
                .andExpect(status().isCreated())
                .andReturn();
        String point2Id = objectMapper.readTree(p2Res.getResponse().getContentAsString()).get("data").get("id").asText();

        // 5. Onboard Staff (attendant + bunk manager without approval permission)
        MvcResult staffRes = mockMvc.perform(post("/retailer/staff")
                        .header("Authorization", "Bearer " + retailerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "stationId": "%s",
                                  "firstName": "Ravi",
                                  "lastName": "Kumar",
                                  "email": "ravi.staff@krishnafuels.com",
                                  "phoneNumber": "+91 98480 99999",
                                  "employeeCode": "EMP-101",
                                  "designation": "Bunk Manager",
                                  "preferredShiftType": "MORNING",
                                  "isBunkManager": true,
                                  "grantCorrectionApproval": false,
                                  "initialPassword": "Staff@2026"
                                }
                                """.formatted(stationId)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.bunkManager").value(true))
                .andExpect(jsonPath("$.data.hasCorrectionApprovalPermission").value(false))
                .andReturn();
        String staffProfileId = objectMapper.readTree(staffRes.getResponse().getContentAsString()).get("data").get("id").asText();

        // 6. Configure Morning & Overnight Night Shifts
        MvcResult morningCfg = mockMvc.perform(post("/retailer/stations/" + stationId + "/shifts/configs")
                        .header("Authorization", "Bearer " + retailerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "name": "Morning Shift",
                                  "shiftType": "MORNING",
                                  "startTime": "06:00:00",
                                  "endTime": "14:00:00"
                                }
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.overnight").value(false))
                .andReturn();
        String morningShiftId = objectMapper.readTree(morningCfg.getResponse().getContentAsString()).get("data").get("id").asText();

        mockMvc.perform(post("/retailer/stations/" + stationId + "/shifts/configs")
                        .header("Authorization", "Bearer " + retailerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "name": "Night Shift",
                                  "shiftType": "NIGHT",
                                  "startTime": "22:00:00",
                                  "endTime": "06:00:00"
                                }
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.overnight").value(true));

        // 7. Assign Staff to Morning Shift for Point 1
        MvcResult assignRes = mockMvc.perform(post("/retailer/shifts/assignments")
                        .header("Authorization", "Bearer " + retailerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "stationId": "%s",
                                  "shiftConfigId": "%s",
                                  "staffProfileId": "%s",
                                  "dispensingPointId": "%s",
                                  "shiftDate": "2026-12-13"
                                }
                                """.formatted(stationId, morningShiftId, staffProfileId, point1Id)))
                .andExpect(status().isCreated())
                .andReturn();
        String assignmentId = objectMapper.readTree(assignRes.getResponse().getContentAsString()).get("data").get("id").asText();

        // One assignment per nozzle: a reading is only accepted for the assigned one
        MvcResult assign2Res = mockMvc.perform(post("/retailer/shifts/assignments")
                        .header("Authorization", "Bearer " + retailerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "stationId": "%s",
                                  "shiftConfigId": "%s",
                                  "staffProfileId": "%s",
                                  "dispensingPointId": "%s",
                                  "shiftDate": "2026-12-13"
                                }
                                """.formatted(stationId, morningShiftId, staffProfileId, point2Id)))
                .andExpect(status().isCreated())
                .andReturn();
        String assignment2Id = objectMapper.readTree(assign2Res.getResponse().getContentAsString()).get("data").get("id").asText();

        // 8. Login as Staff, clock in, capture opening & closing readings (Point 1: 15000 -> 15800 = 800 L, Point 2: 20000 -> 20600 = 600 L)
        MvcResult staffLogin = mockMvc.perform(post("/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "userName": "ravi.staff@krishnafuels.com",
                                  "password": "Staff@2026"
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.role").value("STAFF"))
                .andReturn();
        String staffToken = objectMapper.readTree(staffLogin.getResponse().getContentAsString()).get("data").get("accessToken").asText();

        mockMvc.perform(post("/staff/shifts/" + assignmentId + "/clock-in")
                        .header("Authorization", "Bearer " + retailerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("ACTIVE"));

        MvcResult r1Open = mockMvc.perform(post("/staff/readings/opening")
                        .header("Authorization", "Bearer " + staffToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "shiftAssignmentId": "%s",
                                  "dispensingPointId": "%s",
                                  "ocrDetectedValue": 15000,
                                  "openingTotalizerLiters": 15000,
                                  "imageUrl": "/uploads/p1-open.jpg"
                                }
                                """.formatted(assignmentId, point1Id)))
                .andExpect(status().isCreated())
                .andReturn();
        String reading1Id = objectMapper.readTree(r1Open.getResponse().getContentAsString()).get("data").get("id").asText();

        mockMvc.perform(post("/staff/readings/closing")
                        .header("Authorization", "Bearer " + staffToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "readingId": "%s",
                                  "ocrDetectedValue": 15800,
                                  "closingTotalizerLiters": 15800,
                                  "imageUrl": "/uploads/p1-close.jpg"
                                }
                                """.formatted(reading1Id)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.consumedLiters").value(800))
                .andExpect(jsonPath("$.data.canEdit").value(false));

        MvcResult r2Open = mockMvc.perform(post("/staff/readings/opening")
                        .header("Authorization", "Bearer " + staffToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "shiftAssignmentId": "%s",
                                  "dispensingPointId": "%s",
                                  "ocrDetectedValue": 20000,
                                  "openingTotalizerLiters": 20000,
                                  "imageUrl": "/uploads/p2-open.jpg"
                                }
                                """.formatted(assignment2Id, point2Id)))
                .andExpect(status().isCreated())
                .andReturn();
        String reading2Id = objectMapper.readTree(r2Open.getResponse().getContentAsString()).get("data").get("id").asText();

        mockMvc.perform(post("/staff/readings/closing")
                        .header("Authorization", "Bearer " + staffToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "readingId": "%s",
                                  "ocrDetectedValue": 20600,
                                  "closingTotalizerLiters": 20600,
                                  "imageUrl": "/uploads/p2-close.jpg"
                                }
                                """.formatted(reading2Id)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.consumedLiters").value(600));

        // Verify shared tank balance: 10000 - 800 - 600 = 8600
        mockMvc.perform(get("/retailer/stations")
                        .header("Authorization", "Bearer " + retailerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[0].tanks[0].currentVolumeLiters").value(8600));

        // 9. Controlled correction workflow:
        // Staff requests correction -> Bunk manager without explicit permission gets 403 -> Retailer approves -> Staff edits once -> Locked again
        MvcResult corrRes = mockMvc.perform(post("/staff/readings/" + reading1Id + "/correction-request")
                        .header("Authorization", "Bearer " + staffToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "proposedOpeningLiters": 15000,
                                  "proposedClosingLiters": 15750,
                                  "reason": "OCR misread 7 as 8 on closing digit",
                                  "evidenceImageUrl": "/uploads/p1-close-zoom.jpg"
                                }
                                """))
                .andExpect(status().isCreated())
                .andReturn();
        String correctionId = objectMapper.readTree(corrRes.getResponse().getContentAsString()).get("data").get("id").asText();

        // Bunk manager without READING_CORRECTION:APPROVE is forbidden
        mockMvc.perform(post("/retailer/corrections/" + correctionId + "/review")
                        .header("Authorization", "Bearer " + staffToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"approved": true, "reviewNotes": "Self approve attempt"}
                                """))
                .andExpect(status().isForbidden());

        // Retailer approves correction -> grants single-use edit
        mockMvc.perform(post("/retailer/corrections/" + correctionId + "/review")
                        .header("Authorization", "Bearer " + retailerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"approved": true, "reviewNotes": "Verified zoomed meter photo"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("APPROVED"));

        // Staff applies approved revision (750 L instead of 800 L -> +50 L added back to shared tank = 8650 L)
        mockMvc.perform(put("/staff/readings/" + reading1Id)
                        .header("Authorization", "Bearer " + staffToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "correctedOpeningLiters": 15000,
                                  "correctedClosingLiters": 15750
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.consumedLiters").value(750))
                .andExpect(jsonPath("$.data.canEdit").value(false))
                .andExpect(jsonPath("$.data.revisionNumber").value(2));

        // Second edit attempt is rejected because edit grant is single-use
        mockMvc.perform(put("/staff/readings/" + reading1Id)
                        .header("Authorization", "Bearer " + staffToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"correctedClosingLiters": 15700}
                                """))
                .andExpect(status().isBadRequest());

        // Verify Daily Sales auto-finalizes after all configured shifts complete and recalculates after correction
        mockMvc.perform(post("/staff/shifts/" + assignmentId + "/clock-out")
                        .header("Authorization", "Bearer " + retailerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("COMPLETED"));

        mockMvc.perform(get("/retailer/stations/" + stationId + "/daily-sales")
                        .param("date", "2026-12-13")
                        .header("Authorization", "Bearer " + retailerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.totalSalesLiters").value(1350))
                .andExpect(jsonPath("$.data.nozzleWiseSales.length()").value(2))
                .andExpect(jsonPath("$.data.fuelTypeWiseSales[0].fuelType").value("PETROL"))
                .andExpect(jsonPath("$.data.fuelTypeWiseSales[0].litersSold").value(1350));

        // Update nozzle dispensing unit & status
        mockMvc.perform(put("/retailer/stations/" + stationId + "/dispensing-points/" + point1Id)
                        .header("Authorization", "Bearer " + retailerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "tankId": "%s",
                                  "pointCode": "P1",
                                  "name": "Point 1 - Petrol Updated",
                                  "dispensingUnitName": "Island A"
                                }
                                """.formatted(tankId)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.dispensingUnitName").value("Island A"));

        // Physical reconciliation check (8650 calculated vs 8640 measured = -10 variance -> MATCHED)
        mockMvc.perform(post("/retailer/stations/" + stationId + "/reconciliations")
                        .header("Authorization", "Bearer " + retailerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "tankId": "%s",
                                  "measuredDipLiters": 8640,
                                  "notes": "Evening dip check"
                                }
                                """.formatted(tankId)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.calculatedVolumeLiters").value(8650))
                .andExpect(jsonPath("$.data.varianceLiters").value(-10))
                .andExpect(jsonPath("$.data.status").value("MATCHED"));

        // Retailer Station Profile, AI Forecast Scenario, Dip Reading, Alerts & Disputes
        mockMvc.perform(put("/retailer/stations/" + stationId + "/profile")
                        .header("Authorization", "Bearer " + retailerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "officialEmail": "dealer@krishnafuels.com",
                                  "pesoLicenseNumber": "PESO/AP/VJA/2019/8812",
                                  "syncMode": "IoT ATG Probes"
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.officialEmail").value("dealer@krishnafuels.com"))
                .andExpect(jsonPath("$.data.pesoLicenseNumber").value("PESO/AP/VJA/2019/8812"));

        mockMvc.perform(get("/retailer/stations/" + stationId + "/forecast")
                        .param("scenario", "WEEKEND")
                        .header("Authorization", "Bearer " + retailerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.scenario").value("WEEKEND"))
                .andExpect(jsonPath("$.data.scenarioMultiplier").value(1.28))
                .andExpect(jsonPath("$.data.depletionTrajectory").isArray());

        mockMvc.perform(patch("/retailer/tanks/" + tankId + "/dip")
                        .header("Authorization", "Bearer " + retailerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"currentVolumeLiters": 2500}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.riskStatus").value("AT_RISK"))
                .andExpect(jsonPath("$.data.freeUllageLiters").value(17500));

        mockMvc.perform(get("/retailer/alerts")
                        .header("Authorization", "Bearer " + retailerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[0].severity").value("CRITICAL"));

        mockMvc.perform(post("/retailer/disputes")
                        .header("Authorization", "Bearer " + retailerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "stationId": "%s",
                                  "category": "TANKER_DELAY",
                                  "severity": "CRITICAL",
                                  "description": "Tanker delayed past promised window",
                                  "retailerRequestedAction": "Immediate ETA update"
                                }
                                """.formatted(stationId)))
                .andExpect(status().isCreated());

        mockMvc.perform(get("/retailer/disputes")
                        .header("Authorization", "Bearer " + retailerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.totalComplaints", greaterThanOrEqualTo(1)));
    }

    @Test
    void testAdmin11ModulesEndToEnd() throws Exception {
        // Seed Platform Super Admin user directly in test DB
        String adminEmail = "aditya.reddy@fuelcast.in";
        if (userAuthRepository.findByUserNameAndTenantIdAndIsDeletedFalse(adminEmail, AppConstants.DEFAULT_TENANT_ID).isEmpty()) {
            RoleEntity adminRole = roleRepository
                    .findByNameIgnoreCaseAndTenantIdAndIsDeletedFalse(AppConstants.ROLE_ADMIN, AppConstants.DEFAULT_TENANT_ID)
                    .orElseThrow();

            UserEntity adminUser = userRepository.save(UserEntity.builder()
                    .firstName("Aditya")
                    .lastName("Reddy")
                    .email(adminEmail)
                    .role(adminRole)
                    .isActive(true)
                    .tenantId(AppConstants.DEFAULT_TENANT_ID)
                    .build());

            userAuthRepository.save(UserAuthEntity.builder()
                    .userName(adminEmail)
                    .firstName("Aditya")
                    .lastName("Reddy")
                    .encodedPassword(passwordEncoder.encode("Admin@2026"))
                    .user(adminUser)
                    .roleEntity(adminRole)
                    .isActivated(true)
                    .isActive(true)
                    .tenantId(AppConstants.DEFAULT_TENANT_ID)
                    .build());
        }

        MvcResult adminLogin = mockMvc.perform(post("/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"userName": "aditya.reddy@fuelcast.in", "password": "Admin@2026"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.role").value("ADMIN"))
                .andReturn();
        String adminToken = objectMapper.readTree(adminLogin.getResponse().getContentAsString())
                .get("data").get("accessToken").asText();

        // 1. Onboard Distributor Partner
        mockMvc.perform(post("/admin/distributors")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "name": "Deccan Fuels Distribution",
                                  "code": "DFD-HYD",
                                  "region": "Hyderabad, TS",
                                  "contactPerson": "K. Rajasekhar",
                                  "phoneNumber": "+91 99890 22331",
                                  "email": "rajasekhar@deccanfuels.in",
                                  "planTier": "ENTERPRISE",
                                  "maxPumpsQuota": 50
                                }
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.planTier").value("ENTERPRISE"));

        // 2. Platform Overview, Pumps Registry, Data Connections, Forecast Accuracy, Team & User Directory
        mockMvc.perform(get("/admin/dashboard").header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.totalDistributors", greaterThanOrEqualTo(1)));
        mockMvc.perform(get("/admin/pumps").header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk());
        mockMvc.perform(get("/admin/data-connections").header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk());
        mockMvc.perform(get("/admin/forecast-accuracy").header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk());
        mockMvc.perform(get("/admin/team").header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk());
        mockMvc.perform(get("/admin/users").header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk());

        // 3. Master Settings & Holiday Surge
        mockMvc.perform(put("/admin/settings")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"criticalRedDays": 1.0, "warningAmberDays": 3.0, "mandatory2fa": true}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.criticalRedDays").value(1.0));

        mockMvc.perform(post("/admin/settings/surges")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "eventName": "Sankranti Highway Exodus",
                                  "startDate": "2027-01-13",
                                  "endDate": "2027-01-16",
                                  "demandMultiplier": 1.35,
                                  "scope": "Highway Corridors",
                                  "fuelTypes": "Petrol & Diesel"
                                }
                                """))
                .andExpect(status().isCreated());

        // 4. WhatsApp Notification Template
        mockMvc.perform(post("/admin/notification-templates")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "templateType": "LOW_STOCK_WARNING",
                                  "language": "EN",
                                  "title": "Critical Low Stock Warning",
                                  "messageBody": "*FuelCast Stock Warning* for {{stationName}}"
                                }
                                """))
                .andExpect(status().isOk());

        // 5. Generate Monthly GST Invoices & Audit Trail
        mockMvc.perform(post("/admin/billing/generate-invoices")
                        .param("billingMonth", "2026-12")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data").isArray());

        mockMvc.perform(get("/admin/audit").header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk());
    }

    @Test
    void testThreeGroundTanksNozzleConfigurationAndDailySensorReadings() throws Exception {
        // Onboard retailer + station with 3 ground tanks (Diesel, Petrol, Power Petrol) + auto-configured nozzles
        MvcResult retRes = mockMvc.perform(post("/distributor/retailers")
                        .header("Authorization", "Bearer " + distributorToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "ownerName": "Suresh Reddy",
                                  "businessName": "Balaji Petroleum Center",
                                  "email": "suresh@balajipetrol.in",
                                  "subscriptionPlan": "GOLD",
                                  "initialPassword": "Retailer@2026"
                                }
                                """))
                .andExpect(status().isCreated())
                .andReturn();
        String retailerId = objectMapper.readTree(retRes.getResponse().getContentAsString()).get("data").get("id").asText();

        MvcResult stRes = mockMvc.perform(post("/distributor/stations")
                        .header("Authorization", "Bearer " + distributorToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "retailerId": "%s",
                                  "name": "Balaji Highway Station",
                                  "stationCode": "FC-HYD-09",
                                  "city": "Hyderabad",
                                  "tanks": [
                                    {
                                      "tankName": "Ground Tank Diesel",
                                      "fuelType": "DIESEL",
                                      "currentVolumeLiters": 12000,
                                      "capacityLiters": 20000,
                                      "minSafeBufferLiters": 3000,
                                      "avgDailySalesLiters": 2200,
                                      "probeCode": "ATG-HYD-01",
                                      "nozzleCount": 3,
                                      "nozzlePrefix": "Diesel Nozzle"
                                    },
                                    {
                                      "tankName": "Ground Tank Petrol",
                                      "fuelType": "PETROL",
                                      "currentVolumeLiters": 9500,
                                      "capacityLiters": 15000,
                                      "minSafeBufferLiters": 2500,
                                      "avgDailySalesLiters": 1500,
                                      "probeCode": "ATG-HYD-02",
                                      "nozzleCount": 2,
                                      "nozzlePrefix": "Petrol Nozzle"
                                    },
                                    {
                                      "tankName": "Ground Tank Power Petrol",
                                      "fuelType": "POWER_PETROL",
                                      "currentVolumeLiters": 7000,
                                      "capacityLiters": 10000,
                                      "minSafeBufferLiters": 1500,
                                      "avgDailySalesLiters": 500,
                                      "probeCode": "ATG-HYD-03",
                                      "nozzleCount": 1,
                                      "nozzlePrefix": "Power Nozzle"
                                    }
                                  ]
                                }
                                """.formatted(retailerId)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.tanks.length()").value(3))
                .andExpect(jsonPath("$.data.tanks[0].configuredNozzleCount").value(3))
                .andExpect(jsonPath("$.data.tanks[0].dispensingPoints.length()").value(3))
                .andReturn();

        JsonNode stData = objectMapper.readTree(stRes.getResponse().getContentAsString()).get("data");
        String petrolTankId = stData.get("tanks").get(1).get("id").asText();

        // Scale Petrol ground tank nozzles from 2 -> 4 dynamically
        mockMvc.perform(post("/distributor/tanks/" + petrolTankId + "/configure-nozzles")
                        .header("Authorization", "Bearer " + distributorToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"nozzleCount": 4, "prefix": "Petrol Nozzle"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.configuredNozzleCount").value(4))
                .andExpect(jsonPath("$.data.dispensingPoints.length()").value(4));

        // Duplicate stationCode must return 400 Bad Request instead of 500
        mockMvc.perform(post("/distributor/stations")
                        .header("Authorization", "Bearer " + distributorToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "retailerId": "%s",
                                  "name": "Duplicate Station",
                                  "stationCode": "FC-HYD-09"
                                }
                                """.formatted(retailerId)))
                .andExpect(status().isBadRequest());

        // Ingest daily sensor reading and verify sensor history
        mockMvc.perform(post("/distributor/tanks/" + petrolTankId + "/sensor-reading")
                        .header("Authorization", "Bearer " + distributorToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "measuredVolumeLiters": 8900,
                                  "temperatureCelsius": 29.1,
                                  "waterLevelMm": 0.0,
                                  "sensorSource": "ATG_SENSOR"
                                }
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.measuredVolumeLiters").value(8900));

        mockMvc.perform(get("/distributor/tanks/" + petrolTankId + "/sensor-history")
                        .header("Authorization", "Bearer " + distributorToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.length()").value(1))
                .andExpect(jsonPath("$.data[0].measuredVolumeLiters").value(8900));
    }
}

