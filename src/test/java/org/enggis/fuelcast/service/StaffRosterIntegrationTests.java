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
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import java.time.LocalDate;
import java.time.ZoneId;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class StaffRosterIntegrationTests {

    private static final String PASSWORD = "FuelCast@2026";
    private static final ZoneId STATION_ZONE = ZoneId.of("Asia/Kolkata");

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

    private final LocalDate today = LocalDate.now(STATION_ZONE);
    private final LocalDate tomorrow = today.plusDays(1);

    private String key;
    private String retailerToken;
    private String stationId;
    private String nozzle1;
    private String nozzle2;
    private String ravi;
    private String suresh;
    private String morning;
    private String evening;

    @BeforeEach
    void setUp() throws Exception {
        key = UUID.randomUUID().toString().substring(0, 8);
        retailerToken = newRetailer(key);
        JsonNode station = newStation(retailerToken, key);
        stationId = station.get("id").asText();
        String tankId = station.get("tanks").get(0).get("id").asText();
        nozzle1 = newNozzle(tankId, "N1");
        nozzle2 = newNozzle(tankId, "N2");
        ravi = newStaff("Ravi", "ravi." + key + "@fuels.in");
        suresh = newStaff("Suresh", "suresh." + key + "@fuels.in");
        morning = newShift("Morning Shift", "MORNING", "06:00:00", "14:00:00");
        evening = newShift("Evening Shift", "EVENING", "14:00:00", "22:00:00");
    }

    @Test
    void assignsWholePumpAndRejectsDoubleBookedNozzleWithoutPartialWrites() throws Exception {
        assign(morning, ravi, today, nozzle1).andExpect(status().isCreated());

        assign(morning, suresh, today, nozzle2, nozzle1)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value(containsString("already assigned to Ravi")));
        roster(today).andExpect(jsonPath("$.data", hasSize(1)));

        assign(evening, suresh, today, nozzle1, nozzle2)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data", hasSize(2)));
    }

    @Test
    void rejectsOverlappingDutyForOnePersonButAllowsBackToBackShifts() throws Exception {
        String midday = newShift("Midday Shift", "CUSTOM", "12:00:00", "16:00:00");
        assign(morning, ravi, today, nozzle1).andExpect(status().isCreated());

        assign(midday, ravi, today, nozzle2)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value(containsString("Overlapping duty")));
        assign(evening, ravi, today, nozzle2).andExpect(status().isCreated());
    }

    @Test
    void overnightShiftBlocksTheFollowingMorningOnlyWhereTimesOverlap() throws Exception {
        String night = newShift("Night Shift", "NIGHT", "22:00:00", "07:00:00");
        assign(night, ravi, today, nozzle1).andExpect(status().isCreated());
        assign(morning, suresh, tomorrow, nozzle1).andExpect(status().isBadRequest());
        assign(evening, suresh, tomorrow, nozzle1).andExpect(status().isCreated());
    }

    @Test
    void cancellingFreesTheNozzleAndOnlyScheduledAssignmentsCanBeCancelled() throws Exception {
        String first = idOfFirst(assign(morning, ravi, tomorrow, nozzle1));
        changeStatus(first, "CANCELLED").andExpect(status().isOk());

        String second = idOfFirst(assign(morning, suresh, tomorrow, nozzle1).andExpect(status().isCreated()));
        changeStatus(second, "ACTIVE").andExpect(status().isOk());
        changeStatus(second, "CANCELLED").andExpect(status().isBadRequest());
    }

    @Test
    void staffListReportsDutyStatusAndCurrentAssignment() throws Exception {
        staffList().andExpect(jsonPath("$.data[?(@.id=='" + ravi + "')].dutyStatus").value("OFF_DUTY"));

        changeStatus(idOfFirst(assign(morning, ravi, today, nozzle1, nozzle2)), "ACTIVE").andExpect(status().isOk());

        staffList()
                .andExpect(jsonPath("$.data[?(@.id=='" + ravi + "')].dutyStatus").value("ON_DUTY"))
                .andExpect(jsonPath("$.data[?(@.id=='" + ravi + "')].currentAssignment.shiftName").value("Morning Shift"))
                .andExpect(jsonPath("$.data[?(@.id=='" + ravi + "')].currentAssignment.dispensingUnitNames[0]").value("Pump 01"))
                .andExpect(jsonPath("$.data[?(@.id=='" + suresh + "')].dutyStatus").value("OFF_DUTY"));
    }

    @Test
    void deactivatingStaffCancelsUpcomingDutyAndEndsAccess() throws Exception {
        String staffToken = login("ravi." + key + "@fuels.in");
        assign(morning, ravi, tomorrow, nozzle1).andExpect(status().isCreated());

        send(patch("/retailer/staff/" + ravi + "/status"), retailerToken, "{\"isActive\": false}")
                .andExpect(status().isOk());

        roster(tomorrow).andExpect(jsonPath("$.data[0].status").value("CANCELLED"));
        assign(morning, ravi, tomorrow, nozzle2).andExpect(status().isBadRequest());
        int code = send(get("/staff/shifts/my-shifts"), staffToken, null).andReturn().getResponse().getStatus();
        assertThat(code).isIn(401, 403);
    }

    @Test
    void shiftWithUpcomingRosterCannotBeDeactivatedAndInactiveShiftCannotBeRostered() throws Exception {
        String assignment = idOfFirst(assign(morning, ravi, tomorrow, nozzle1));
        shiftStatus(morning, false)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value(containsString("1 upcoming roster assignment")));

        changeStatus(assignment, "CANCELLED").andExpect(status().isOk());
        shiftStatus(morning, false).andExpect(status().isOk()).andExpect(jsonPath("$.data.active").value(false));
        assign(morning, ravi, tomorrow, nozzle1).andExpect(status().isBadRequest());
    }

    @Test
    void editingShiftTimesMovesUpcomingDutyAndRollsBackOnClash() throws Exception {
        assign(morning, ravi, tomorrow, nozzle1).andExpect(status().isCreated());

        editShift(morning, "05:00:00", "13:00:00").andExpect(status().isOk());
        String expected = tomorrow.atTime(5, 0).atZone(STATION_ZONE).toInstant().toString();
        roster(tomorrow).andExpect(jsonPath("$.data[0].scheduledStartAt").value(expected));

        assign(evening, suresh, tomorrow, nozzle1).andExpect(status().isCreated());
        editShift(morning, "05:00:00", "15:00:00").andExpect(status().isBadRequest());
        send(get("/retailer/stations/" + stationId + "/shifts/configs"), retailerToken, null)
                .andExpect(jsonPath("$.data[0].endTime").value("13:00:00"));
    }

    @Test
    void shiftCountsAsCompletedOnlyWhenEveryNozzleAssignmentIsCompleted() throws Exception {
        JsonNode pair = data(assign(morning, ravi, today, nozzle1, nozzle2));
        String url = "/retailer/stations/" + stationId + "/daily-sales?date=" + today;

        changeStatus(pair.get(0).get("id").asText(), "COMPLETED").andExpect(status().isOk());
        send(get(url), retailerToken, null).andExpect(jsonPath("$.data.completedShiftsCount").value(0));
        changeStatus(pair.get(1).get("id").asText(), "COMPLETED").andExpect(status().isOk());
        send(get(url), retailerToken, null).andExpect(jsonPath("$.data.completedShiftsCount").value(1));
    }

    @Test
    void anotherRetailerCannotReadOrChangeThisRoster() throws Exception {
        String otherToken = newRetailer("other" + key);
        send(post("/retailer/shifts/assignments/bulk"), otherToken, rosterBody(morning, ravi, today, nozzle1))
                .andExpect(status().isForbidden());
        send(patch("/retailer/stations/" + stationId + "/shifts/configs/" + morning + "/status"), otherToken,
                "{\"isActive\": false}").andExpect(status().isForbidden());
        send(get("/retailer/stations/" + stationId + "/shifts/assignments"), otherToken, null)
                .andExpect(status().isForbidden());
    }

    // --- helpers ---

    private ResultActions assign(String shiftId, String staffId, LocalDate date, String... nozzles) throws Exception {
        return send(post("/retailer/shifts/assignments/bulk"), retailerToken, rosterBody(shiftId, staffId, date, nozzles));
    }

    private String rosterBody(String shiftId, String staffId, LocalDate date, String... nozzles) {
        return """
                {"stationId": "%s", "shiftConfigId": "%s", "staffProfileId": "%s", "shiftDate": "%s",
                 "dispensingPointIds": ["%s"]}
                """.formatted(stationId, shiftId, staffId, date, String.join("\",\"", nozzles));
    }

    private ResultActions roster(LocalDate date) throws Exception {
        return send(get("/retailer/stations/" + stationId + "/shifts/assignments?shiftDate=" + date), retailerToken, null);
    }

    private ResultActions staffList() throws Exception {
        return send(get("/retailer/staff?stationId=" + stationId), retailerToken, null).andExpect(status().isOk());
    }

    private ResultActions changeStatus(String assignmentId, String status) throws Exception {
        return send(patch("/retailer/shifts/assignments/" + assignmentId + "/status?status=" + status), retailerToken, null);
    }

    private ResultActions shiftStatus(String shiftId, boolean active) throws Exception {
        return send(patch("/retailer/stations/" + stationId + "/shifts/configs/" + shiftId + "/status"), retailerToken,
                "{\"isActive\": " + active + "}");
    }

    private ResultActions editShift(String shiftId, String start, String end) throws Exception {
        return send(put("/retailer/stations/" + stationId + "/shifts/configs/" + shiftId), retailerToken,
                "{\"startTime\": \"" + start + "\", \"endTime\": \"" + end + "\"}");
    }

    private ResultActions send(MockHttpServletRequestBuilder request, String token, String body) throws Exception {
        if (token != null) {
            request.header("Authorization", "Bearer " + token);
        }
        if (body != null) {
            request.contentType(MediaType.APPLICATION_JSON).content(body);
        }
        return mockMvc.perform(request);
    }

    private JsonNode data(ResultActions result) throws Exception {
        return objectMapper.readTree(result.andReturn().getResponse().getContentAsString()).get("data");
    }

    private String idOfFirst(ResultActions result) throws Exception {
        return data(result.andExpect(status().isCreated())).get(0).get("id").asText();
    }

    private String login(String userName) throws Exception {
        return data(send(post("/auth/login"), null,
                "{\"userName\": \"" + userName + "\", \"password\": \"" + PASSWORD + "\"}")
                .andExpect(status().isOk())).get("accessToken").asText();
    }

    private String newRetailer(String suffix) throws Exception {
        String email = "owner." + suffix + "@fuels.in";
        data(send(post("/distributor/retailers"), distributorToken(), """
                {"ownerName": "Owner", "businessName": "Fuels %s", "email": "%s",
                 "subscriptionPlan": "GOLD", "initialPassword": "%s"}
                """.formatted(suffix, email, PASSWORD)).andExpect(status().isCreated()));
        return login(email);
    }

    private JsonNode newStation(String token, String suffix) throws Exception {
        String retailerId = userRepository.findByEmailIgnoreCaseAndTenantIdAndIsDeletedFalse(
                "owner." + suffix + "@fuels.in", AppConstants.DEFAULT_TENANT_ID).orElseThrow().getRetailerId().toString();
        return data(send(post("/retailer/stations"), token, """
                {"retailerId": "%s", "name": "Station", "stationCode": "FC-%s", "city": "Vijayawada",
                 "tanks": [{"tankName": "Main", "fuelType": "DIESEL", "currentVolumeLiters": 10000,
                            "capacityLiters": 25000, "minSafeBufferLiters": 2000, "avgDailySalesLiters": 1500}]}
                """.formatted(retailerId, suffix)).andExpect(status().isCreated()));
    }

    private String newNozzle(String tankId, String code) throws Exception {
        return data(send(post("/retailer/stations/" + stationId + "/dispensing-points"), retailerToken, """
                {"tankId": "%s", "pointCode": "%s", "name": "Nozzle %s", "dispensingUnitName": "Pump 01"}
                """.formatted(tankId, code, code)).andExpect(status().isCreated())).get("id").asText();
    }

    private String newStaff(String firstName, String email) throws Exception {
        return data(send(post("/retailer/staff"), retailerToken, """
                {"stationId": "%s", "firstName": "%s", "email": "%s", "employeeCode": "%s", "initialPassword": "%s"}
                """.formatted(stationId, firstName, email, firstName + key, PASSWORD))
                .andExpect(status().isCreated())).get("id").asText();
    }

    private String newShift(String name, String type, String start, String end) throws Exception {
        return data(send(post("/retailer/stations/" + stationId + "/shifts/configs"), retailerToken, """
                {"name": "%s", "shiftType": "%s", "startTime": "%s", "endTime": "%s"}
                """.formatted(name, type, start, end)).andExpect(status().isCreated())).get("id").asText();
    }

    private String distributorToken() throws Exception {
        String email = "roster.dist@krishnapetroleum.in";
        String tenantId = AppConstants.DEFAULT_TENANT_ID;
        if (!userRepository.existsByEmailIgnoreCaseAndTenantIdAndIsDeletedFalse(email, tenantId)) {
            RoleEntity role = roleRepository.findByNameIgnoreCaseAndTenantIdAndIsDeletedFalse(
                    AppConstants.ROLE_DISTRIBUTOR, tenantId).orElseThrow();
            DistributorEntity distributor = distributorRepository.save(DistributorEntity.builder()
                    .name("Roster Logistics").code("RST-DIST-01").region("Vijayawada").contactPerson("Anil")
                    .phoneNumber("+91 98480 33333").email(email).isActive(true).tenantId(tenantId).build());
            UserEntity user = userRepository.save(UserEntity.builder()
                    .firstName("Anil").lastName("V").email(email).role(role).distributorId(distributor.getId())
                    .isActive(true).tenantId(tenantId).build());
            distributor.setOwnerUserId(user.getId());
            distributorRepository.save(distributor);
            userAuthRepository.save(UserAuthEntity.builder()
                    .userName(email).firstName("Anil").lastName("V").encodedPassword(passwordEncoder.encode(PASSWORD))
                    .user(user).roleEntity(role).isActivated(true).isActive(true).tenantId(tenantId).build());
        }
        return login(email);
    }
}
