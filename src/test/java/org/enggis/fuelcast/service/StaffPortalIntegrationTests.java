package org.enggis.fuelcast.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.enggis.fuelcast.service.constants.AppConstants;
import org.enggis.fuelcast.service.entity.*;
import org.enggis.fuelcast.service.repository.*;
import org.enggis.fuelcast.service.service.OcrClient;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.Executors;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** The staff portal with photo enforcement on. The OCR engine is stubbed; everything behind it is real. */
@SpringBootTest(properties = "fuelcast.app.ocr.enforced=true")
@AutoConfigureMockMvc
@ActiveProfiles("test")
class StaffPortalIntegrationTests {

    private static final String PASSWORD = "FuelCast@2026";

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
    private FuelTankRepository tankRepository;
    @Autowired
    private ReadingCorrectionRequestRepository correctionRepository;
    @Autowired
    private MeterReadingRepository readingRepository;
    @Autowired
    private MeterReadingRevisionRepository revisionRepository;
    @Autowired
    private PasswordEncoder passwordEncoder;
    @MockitoBean
    private OcrClient ocrClient;

    private final LocalDate day = LocalDate.now(ZoneId.of("Asia/Kolkata")).minusDays(1);

    private String key;
    private String owner;
    private String stationId;
    private String tankId;
    private String nozzle1;
    private String nozzle2;
    private String raviId;
    private String sureshId;
    private String ravi;
    private String suresh;
    private String raviPhone;
    private String morning;
    private String evening;
    private String raviN1;
    private String raviN2;

    @BeforeEach
    void setUp() throws Exception {
        key = UUID.randomUUID().toString().substring(0, 8);
        owner = newRetailer(key);
        JsonNode station = newStation();
        stationId = station.get("id").asText();
        tankId = station.get("tanks").get(0).get("id").asText();
        nozzle1 = newNozzle("N1", 1000);
        nozzle2 = newNozzle("N2", 5000);
        raviPhone = "9" + String.format("%09d", Math.abs(key.hashCode()) % 1_000_000_000);
        raviId = newStaff("Ravi", "+91 " + raviPhone.substring(0, 5) + " " + raviPhone.substring(5), false);
        sureshId = newStaff("Suresh", null, false);
        ravi = login("ravi." + key + "@fuels.in");
        suresh = login("suresh." + key + "@fuels.in");
        morning = newShift("Morning Shift", "MORNING", "06:00:00", "14:00:00");
        evening = newShift("Evening Shift", "EVENING", "14:00:00", "22:00:00");
        JsonNode duty = roster(morning, raviId, nozzle1, nozzle2);
        raviN1 = duty.get(0).get("id").asText();
        raviN2 = duty.get(1).get("id").asText();
        setPrice(100);
    }

    // --- login and scope ---

    @Test
    void staffSignInWithPhoneAndGetOnlyStaffModules() throws Exception {
        for (String userName : List.of(raviPhone, "+91 " + raviPhone, "ravi." + key + "@fuels.in")) {
            send(post("/auth/login"), null, json("userName", userName, "password", PASSWORD))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.data.role").value("STAFF"))
                    .andExpect(jsonPath("$.data.modules[*].moduleKey", hasItems(
                            "MY_DUTY", "FUEL_TESTING", "SHIFT_HANDOVER", "READING_EDIT_REQUESTS", "MY_SHIFT_HISTORY")))
                    .andExpect(jsonPath("$.data.modules[*].moduleKey", not(hasItem("TANK_DIP"))))
                    .andExpect(jsonPath("$.data.modules[*].moduleKey", not(hasItem("STAFF_MANAGEMENT"))));
        }
        send(post("/auth/login"), null, json("userName", raviPhone, "password", "wrong")).andExpect(status().isBadRequest());
    }

    @Test
    void staffCannotReachOwnerDataOrOtherPeoplesWork() throws Exception {
        for (String path : List.of("/readings", "/corrections", "/handovers", "/duties", "/fuel-testing", "/dip-comparison",
                "/operations-settings", "/daily-sales")) {
            send(get("/retailer/stations/" + stationId + path), ravi, null).andExpect(status().isForbidden());
        }
        send(get("/retailer/reading-edit-requests"), ravi, null).andExpect(status().isForbidden());
        send(get("/retailer/staff"), ravi, null).andExpect(status().isForbidden());
        send(get("/staff/my-duty"), owner, null).andExpect(status().isForbidden());

        opening(suresh, raviN1, nozzle1, 1000).andExpect(status().isForbidden());
        String reading = idOf(opening(ravi, raviN1, nozzle1, 1000));
        send(get("/staff/readings/" + reading + "/edit-status"), suresh, null).andExpect(status().isNotFound());
        closing(suresh, reading, 1100).andExpect(status().isForbidden());
        send(post("/staff/handovers/submit"), suresh, submitBody(raviN1, 0, 0, 0)).andExpect(status().isNotFound());
    }

    // --- photo-first readings ---

    @Test
    void staffCannotTypeReadingsOrSkipTheClosingFlow() throws Exception {
        send(post("/staff/readings/opening"), ravi, """
                {"shiftAssignmentId": "%s", "dispensingPointId": "%s", "ocrDetectedValue": 900,
                 "openingTotalizerLiters": 900, "imageUrl": "/uploads/x.jpg"}
                """.formatted(raviN1, nozzle1)).andExpect(status().isBadRequest());
        opening(ravi, raviN1, nozzle2, 5000).andExpect(status().isForbidden());
        send(post("/staff/shifts/" + raviN1 + "/clock-in"), ravi, null).andExpect(status().isForbidden());
        send(post("/staff/shifts/" + raviN1 + "/clock-out"), ravi, null).andExpect(status().isForbidden());
        send(post("/staff/handovers/outgoing-reading"), ravi, """
                {"ocrDetectedValue": 1, "closingTotalizerLiters": 1, "imageUrl": "/uploads/x.jpg"}
                """).andExpect(status().isBadRequest());
    }

    @Test
    void aPhotoWorksOnceAndOnlyForThePersonWhoTookIt() throws Exception {
        String photo = photo(suresh, 1000);
        openingWith(ravi, raviN1, nozzle1, photo).andExpect(status().isNotFound());

        byte[] image = UUID.randomUUID().toString().getBytes();
        String own = photo(ravi, 1000, image);
        openingWith(ravi, raviN1, nozzle1, own).andExpect(status().isCreated());
        openingWith(ravi, raviN2, nozzle2, own).andExpect(status().isBadRequest());
        // The same file uploaded again is refused before it is even read
        send(post("/staff/ocr/extract-meter"), ravi, json("imageUrl", upload(ravi, image)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value(containsString("already used")));
    }

    @Test
    void aScreenWithTwoNozzlesNeedsAChoiceAndServesEachNozzleOnce() throws Exception {
        byte[] image = UUID.randomUUID().toString().getBytes();
        String first = twoNozzlePhoto(ravi, image);
        openingWith(ravi, raviN1, nozzle1, first).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value(containsString("Choose the one for this nozzle")));
        select(ravi, first, 2).andExpect(status().isBadRequest());
        select(suresh, first, 0).andExpect(status().isNotFound());
        select(ravi, first, 0).andExpect(status().isOk()).andExpect(jsonPath("$.data.detectedValue").value(12543.67));
        openingWith(ravi, raviN1, nozzle1, first).andExpect(status().isCreated());
        select(ravi, first, 1).andExpect(status().isBadRequest());

        String second = twoNozzlePhoto(ravi, image);
        select(ravi, second, 0).andExpect(status().isBadRequest());
        select(ravi, second, 1).andExpect(status().isOk())
                .andExpect(jsonPath("$.data.readings[0].alreadyUsed").value(true));
        openingWith(ravi, raviN2, nozzle2, second).andExpect(status().isCreated());

        // Both rows are used now
        send(post("/staff/ocr/extract-meter"), ravi, json("imageUrl", upload(ravi, image)))
                .andExpect(status().isBadRequest());
    }

    @Test
    void openingThatDiffersFromTheLastClosingIsFlaggedForTheOwner() throws Exception {
        completeMorning(1200, 5300, 50000);
        roster(evening, sureshId, nozzle1, nozzle2);
        JsonNode duty = data(send(get("/staff/my-duty"), suresh, null)).get("incomingHandovers");
        assertThat(duty).hasSize(2);
        JsonNode nozzle = nozzle(stationDuties(), "Suresh", nozzle1);
        openingWith(suresh, nozzle.get("assignmentId").asText(), nozzle1, photo(suresh, 1210))
                .andExpect(jsonPath("$.data.flaggedInconsistent").value(true))
                .andExpect(jsonPath("$.data.flagReason").value(containsString("diff: 10.00 L")));
        ownerNotified("Handover discrepancy");
    }

    // --- a full shift ---

    @Test
    void fullShiftFlowsFromOpeningToTheOwnersDailySales() throws Exception {
        roster(evening, sureshId, nozzle1, nozzle2);
        opening(ravi, raviN1, nozzle1, 1000).andExpect(status().isCreated());
        ownerNotified("Shift started");
        JsonNode half = duty(ravi);
        assertThat(half.get("status").asText()).isEqualTo("ACTIVE");
        assertThat(half.at("/pumps/0/pumpName").asText()).isEqualTo("Pump 01");
        assertThat(half.at("/pumps/0/nozzles/0/state").asText()).isEqualTo("OPEN");
        assertThat(half.at("/pumps/0/nozzles/1/state").asText()).isEqualTo("LOCKED");
        assertThat(half.at("/pumps/0/nozzles/1/previousClosing").decimalValue()).isEqualByComparingTo("5000");
        assertThat(half.at("/nextStaff/0/staffName").asText()).isEqualTo("Suresh");
        String r2 = idOf(opening(ravi, raviN2, nozzle2, 5000));
        String r1 = half.at("/pumps/0/nozzles/0/reading/id").asText();

        test(ravi, raviN1, 1040, 1045, 5).andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.actualLiters").value(5))
                .andExpect(jsonPath("$.data.excessLiters").value(0))
                .andExpect(jsonPath("$.data.reviewStatus").value("APPROVED"));

        closing(ravi, r1, 900).andExpect(status().isBadRequest());
        closing(ravi, r1, 1205).andExpect(status().isOk());
        // Nothing is saved while a nozzle is still open
        send(post("/staff/handovers/submit"), ravi, submitBody(raviN1, 1, 1, 1))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value(containsString("Nozzle N2")));
        assertThat(duty(ravi).get("payment").isNull()).isTrue();
        closing(ravi, r2, 5300).andExpect(status().isOk());

        // Dispensed 205 + 300, less 5 L tested = 500 L at 100 = 50,000
        JsonNode closed = duty(ravi);
        assertThat(closed.at("/totals/dispensedLiters").decimalValue()).isEqualByComparingTo("505");
        assertThat(closed.at("/totals/expectedAmount").decimalValue()).isEqualByComparingTo("50000");
        send(post("/staff/handovers/submit"), ravi, submitBody(raviN1, 20000, 25000, 4500)).andExpect(status().isOk());
        JsonNode submitted = duty(ravi);
        assertThat(submitted.get("status").asText()).isEqualTo("HANDOVER_PENDING");
        assertThat(submitted.at("/payment/paymentDifference").decimalValue()).isEqualByComparingTo("-500");
        ownerNotified("Shift handover submitted");
        send(post("/staff/handovers/submit"), ravi, submitBody(raviN1, 1, 1, 1)).andExpect(status().isBadRequest());
        test(ravi, raviN1, 1300, 1305, 5).andExpect(status().isBadRequest());
        // 10,000 - 505 dispensed + 5 returned
        assertThat(tankVolume()).isEqualByComparingTo("9500");

        JsonNode waiting = data(send(get("/staff/my-duty"), suresh, null)).get("incomingHandovers");
        assertThat(waiting).hasSize(2);
        String handoverId = waiting.get(0).get("id").asText();
        verify(ravi, handoverId, "ACCEPT", null, null).andExpect(status().isNotFound());
        verify(suresh, handoverId, "ACCEPT", null, null).andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("COMPLETED"));
        assertThat(data(send(get("/staff/my-duty"), suresh, null)).get("incomingHandovers")).isEmpty();

        send(get("/staff/my-history"), ravi, null)
                .andExpect(jsonPath("$.data", hasSize(1)))
                .andExpect(jsonPath("$.data[0].status").value("COMPLETED"));
        send(get("/retailer/stations/" + stationId + "/daily-sales?date=" + day), owner, null)
                .andExpect(jsonPath("$.data.completedShiftsCount").value(1))
                .andExpect(jsonPath("$.data.collections.totalCollected").value(49500))
                .andExpect(jsonPath("$.data.collections.paymentDifference").value(-500))
                .andExpect(jsonPath("$.data.collections.testingLiters").value(5));
    }

    @Test
    void missingPriceIsShownAsUnknownAndFilledInOnceTheOwnerSetsIt() throws Exception {
        String other = newNozzle("N3", 0, newTank("PETROL"));
        JsonNode petrolDuty = roster(morning, sureshId, other);
        String assignment = petrolDuty.get(0).get("id").asText();
        closing(suresh, idOf(opening(suresh, assignment, other, 0)), 10).andExpect(status().isOk());
        send(post("/staff/handovers/submit"), suresh, submitBody(assignment, 1000, 0, 0)).andExpect(status().isOk());
        JsonNode before = duty(suresh);
        assertThat(before.at("/payment/expectedSalesAmount").isNull()).isTrue();
        assertThat(before.at("/totals/missingPrices/0").asText()).isEqualTo("PETROL");

        send(post("/retailer/stations/" + stationId + "/fuel-prices"), owner, """
                {"fuelType": "PETROL", "pricePerLiter": 110}""").andExpect(status().isCreated());
        assertThat(duty(suresh).at("/payment/paymentDifference").decimalValue()).isEqualByComparingTo("-100");
    }

    // --- handover without a successor, discrepancies ---

    @Test
    void handoverWaitsForTheOwnerWhenNobodyIsRosteredNext() throws Exception {
        completeMorning(1200, 5300, 50000);
        ownerNotified("No incoming staff for a handover");
        assertThat(data(send(get("/staff/my-duty"), suresh, null)).get("incomingHandovers")).isEmpty();

        JsonNode next = roster(evening, sureshId, nozzle1, nozzle2);
        assertThat(data(send(get("/staff/my-duty"), suresh, null)).get("incomingHandovers")).hasSize(2);
        changeStatus(raviN1, "COMPLETED").andExpect(status().isBadRequest());

        for (JsonNode a : next) {
            changeStatus(a.get("id").asText(), "CANCELLED").andExpect(status().isOk());
        }
        assertThat(data(send(get("/staff/my-duty"), suresh, null)).get("incomingHandovers")).isEmpty();
        changeStatus(raviN1, "COMPLETED").andExpect(status().isOk());
    }

    @Test
    void discrepancyIsResolvedByAnApprovedCorrectionThatWorksExactlyOnce() throws Exception {
        roster(evening, sureshId, nozzle1, nozzle2);
        completeMorning(1200, 5300, 50000);
        JsonNode waiting = data(send(get("/staff/my-duty"), suresh, null)).get("incomingHandovers");
        JsonNode h1 = waiting.get(0).get("dispensingPointId").asText().equals(nozzle1) ? waiting.get(0) : waiting.get(1);
        String handoverId = h1.get("id").asText();
        String closingReading = h1.get("outgoingReadingId").asText();

        verify(suresh, handoverId, "REPORT_DISCREPANCY", null, "Meter shows more").andExpect(status().isBadRequest());
        verify(suresh, handoverId, "REPORT_DISCREPANCY", photo(suresh, 1250), "Meter shows more")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("DISCREPANCY"))
                .andExpect(jsonPath("$.data.discrepancyLiters").value(50))
                .andExpect(jsonPath("$.data.discrepancyReason").value(containsString("Meter shows more")));
        ownerNotified("Handover discrepancy");

        // Request: needs a photo, only one at a time, only by the person who took the reading
        requestEdit(suresh, closingReading, 1250, "/uploads/e.jpg").andExpect(status().isForbidden());
        requestEdit(ravi, closingReading, 1250, null).andExpect(status().isBadRequest());
        requestEdit(ravi, closingReading, 1200, "/uploads/e.jpg").andExpect(status().isBadRequest());
        String requestId = idOf(requestEdit(ravi, closingReading, 1250, "/uploads/e.jpg").andExpect(status().isCreated()));
        requestEdit(ravi, closingReading, 1260, "/uploads/e.jpg").andExpect(status().isBadRequest());
        editState(closingReading, "PENDING", false, false);
        apply(ravi, closingReading, 1250).andExpect(status().isBadRequest());
        send(patch("/retailer/reading-edit-requests/" + requestId + "/approve"), ravi, "{}").andExpect(status().isForbidden());

        ownerNotified("Reading correction requested");
        send(get("/retailer/reading-edit-requests?status=PENDING"), owner, null)
                .andExpect(jsonPath("$.data[0].requesterName").value("Ravi"))
                .andExpect(jsonPath("$.data[0].pumpName").value("Pump 01"))
                .andExpect(jsonPath("$.data[0].readingType").value("CLOSING"))
                .andExpect(jsonPath("$.data[0].ocrValue").value(1200));
        send(patch("/retailer/reading-edit-requests/" + requestId + "/approve"), owner,
                "{\"reviewNotes\": \"ok\", \"editWindowMinutes\": 15}")
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.status").value("APPROVED"));
        editState(closingReading, "APPROVED", false, true);

        apply(ravi, closingReading, 1249).andExpect(status().isBadRequest());
        apply(suresh, closingReading, 1250).andExpect(status().isForbidden());
        try (var pool = Executors.newFixedThreadPool(2)) {
            Callable<Integer> attempt = () -> apply(ravi, closingReading, 1250).andReturn().getResponse().getStatus();
            List<Integer> results = pool.invokeAll(List.of(attempt, attempt)).stream().map(f -> {
                try {
                    return f.get();
                } catch (Exception e) {
                    throw new IllegalStateException(e);
                }
            }).sorted().toList();
            assertThat(results).containsExactly(200, 400);
        }
        editState(closingReading, "APPLIED", false, false);
        requestEdit(ravi, closingReading, 1255, "/uploads/e.jpg").andExpect(status().isBadRequest());

        MeterReadingEntity reading = readingRepository.findById(UUID.fromString(closingReading)).orElseThrow();
        assertThat(reading.getClosingOcrValue()).isEqualByComparingTo("1200");
        assertThat(reading.getClosingTotalizerLiters()).isEqualByComparingTo("1250");
        assertThat(revisionRepository.findAllByMeterReadingIdOrderByRevisionNumber(reading.getId())).singleElement()
                .satisfies(r -> assertThat(r.getPreviousValue()).isEqualByComparingTo("1200"));
        // 10,000 - 200 - 300, then 50 more once
        assertThat(tankVolume()).isEqualByComparingTo("9450");

        send(get("/staff/handovers/" + handoverId), ravi, null).andExpect(jsonPath("$.data.status").value("RESOLVED"));
        JsonNode duty = duty(ravi);
        assertThat(duty.at("/payment/expectedSalesAmount").decimalValue()).isEqualByComparingTo("55000");
        verify(suresh, waiting.get(0).get("id").asText().equals(handoverId)
                ? waiting.get(1).get("id").asText() : waiting.get(0).get("id").asText(), "ACCEPT", null, null)
                .andExpect(status().isOk());
        send(get("/staff/my-history"), ravi, null).andExpect(jsonPath("$.data[0].status").value("COMPLETED"));
    }

    @Test
    void aMismatchingOpeningReopensAnAcceptedHandover() throws Exception {
        JsonNode next = roster(evening, sureshId, nozzle1, nozzle2);
        completeMorning(1200, 5300, 50000);
        String handoverId = data(send(get("/staff/my-duty"), suresh, null)).at("/incomingHandovers/0/id").asText();
        verify(suresh, handoverId, "ACCEPT", null, null).andExpect(status().isOk());

        openingWith(suresh, next.get(0).get("id").asText(), nozzle1, photo(suresh, 1230)).andExpect(status().isCreated());
        JsonNode n1 = nozzle(stationDuties(), "Ravi", nozzle1);
        assertThat(n1.at("/handover/status").asText()).isEqualTo("DISCREPANCY");
        send(get("/retailer/stations/" + stationId + "/daily-sales?date=" + day), owner, null)
                .andExpect(jsonPath("$.data.finalizationBlocked").value(true));
    }

    @Test
    void rejectedAndExpiredApprovalsKeepTheReadingLocked() throws Exception {
        String reading = idOf(opening(ravi, raviN1, nozzle1, 1000));
        String first = idOf(requestOpeningEdit(reading, 1001));
        send(patch("/retailer/reading-edit-requests/" + first + "/reject"), owner, "{\"reviewNotes\": \"Photo is clear\"}")
                .andExpect(status().isOk());
        openingEditState(reading, "REJECTED", true, false);
        applyOpening(reading, 1001).andExpect(status().isBadRequest());

        String second = idOf(requestOpeningEdit(reading, 1002).andExpect(status().isCreated()));
        send(patch("/retailer/reading-edit-requests/" + second + "/approve"), owner, "{}").andExpect(status().isOk());
        ReadingCorrectionRequestEntity approved = correctionRepository.findById(UUID.fromString(second)).orElseThrow();
        approved.setEditExpiresAt(Instant.now().minusSeconds(1));
        correctionRepository.save(approved);
        openingEditState(reading, "EXPIRED", true, false);
        applyOpening(reading, 1002).andExpect(status().isBadRequest());
        requestOpeningEdit(reading, 1003).andExpect(status().isCreated());
    }

    // --- testing and dips ---

    @Test
    void excessTestingIsFlaggedAndOnlyReturnedFuelIsNotBilled() throws Exception {
        String r1 = idOf(opening(ravi, raviN1, nozzle1, 1000));
        String r2 = idOf(opening(ravi, raviN2, nozzle2, 5000));
        test(ravi, raviN1, 990, 1010, 5).andExpect(status().isBadRequest());
        test(ravi, raviN1, 1010, 1018, 9).andExpect(status().isBadRequest());
        // Typed readings are allowed for testing, but going over the limit needs an explanation
        typedTest(raviN1, 1010, 1005, 0, "x").andExpect(status().isBadRequest());
        typedTest(raviN1, 1010, 1040, 5, "").andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value(containsString("Explain")));
        typedTest(raviN2, 5000, 5005, 5, "").andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.reviewStatus").value("APPROVED"))
                .andExpect(jsonPath("$.data.beforeImageUrl").isEmpty());
        String testId = idOf(typedTest(raviN1, 1010, 1040, 5, "Filter was cleaned").andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.actualLiters").value(30))
                .andExpect(jsonPath("$.data.excessLiters").value(25))
                .andExpect(jsonPath("$.data.reviewStatus").value("FLAGGED_EXCESS")));
        ownerNotified("Excess fuel testing");
        openAlerts("EXCESS_TESTING", "CRITICAL", 1);

        closing(ravi, r1, 1105).andExpect(status().isOk());
        closing(ravi, r2, 5005).andExpect(status().isOk());
        send(post("/staff/handovers/submit"), ravi, submitBody(raviN1, 10000, 0, 0)).andExpect(status().isOk());
        // (105 - 5) + (5 - 5) litres at 100
        assertThat(duty(ravi).at("/payment/expectedSalesAmount").decimalValue()).isEqualByComparingTo("10000");
        send(get("/retailer/stations/" + stationId + "/daily-sales?date=" + day), owner, null)
                .andExpect(jsonPath("$.data.totalSalesLiters").value(100));

        send(get("/staff/fuel-testing/my-records?date=" + day), ravi, null).andExpect(jsonPath("$.data", hasSize(2)));
        send(get("/staff/fuel-testing/my-records?date=" + day), suresh, null).andExpect(jsonPath("$.data", hasSize(0)));
        send(get("/retailer/stations/" + stationId + "/fuel-testing?date=" + day + "&dispensingPointId=" + nozzle1), owner, null)
                .andExpect(jsonPath("$.data", hasSize(1)));

        String review = "/retailer/fuel-testing/" + testId + "/review";
        send(post(review), ravi, "{\"approved\": true}").andExpect(status().isForbidden());
        send(post(review), newRetailer(key + "x"), "{\"approved\": true}").andExpect(status().is4xxClientError());
        send(post(review), owner, "{\"approved\": false, \"reviewNotes\": \"Too much\"}")
                .andExpect(jsonPath("$.data.reviewStatus").value("FLAGGED_EXCESS"));
        openAlerts("EXCESS_TESTING", "CRITICAL", 0);
        send(post(review), owner, "{\"approved\": true}").andExpect(status().isBadRequest());
    }

    // --- evaporation ---

    @Test
    void evaporationKeepsReportedVerifiedPendingAndUnexplainedApart() throws Exception {
        String url = "/retailer/stations/" + stationId + "/evaporation?date=" + day;
        String r1 = idOf(opening(ravi, raviN1, nozzle1, 1000));
        typedTest(raviN1, 1010, 1015, 5, "").andExpect(status().isCreated());

        // Nobody measured the tank on the day before, so the loss is unknown rather than zero
        send(get(url), owner, null).andExpect(status().isOk())
                .andExpect(jsonPath("$.data[0].id").isEmpty())
                .andExpect(jsonPath("$.data[0].expectedBookStockLiters").isEmpty())
                .andExpect(jsonPath("$.data[0].testingReturnedLiters").value(5))
                .andExpect(jsonPath("$.data[0].openNozzles").value(1));
        report(owner, day.minusDays(1), 10000, 0).andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("ATTENTION_REQUIRED"));

        report(ravi, day, 9790, 10).andExpect(status().isForbidden());
        send(put("/retailer/staff/" + raviId), owner, "{\"grantTankDip\": true, \"grantCorrectionApproval\": true}")
                .andExpect(status().isOk());
        ravi = login("ravi." + key + "@fuels.in");
        report(ravi, day, 25001, 10).andExpect(status().isBadRequest());
        report(ravi, day.plusDays(5), 9790, 10).andExpect(status().isBadRequest());
        String id = idOf(report(ravi, day, 9790, 10).andExpect(status().isOk()));
        openAlerts("UNVERIFIED_EVAPORATION", "WARNING", 1);
        send(get("/notifications"), owner, null)
                .andExpect(jsonPath("$.data.items[*].title", hasItem(containsString("Evaporation to verify"))));

        verifyEvaporation(suresh, id, 5).andExpect(status().isForbidden());
        verifyEvaporation(ravi, id, 5).andExpect(status().isBadRequest());
        verifyEvaporation(newRetailer(key + "y"), id, 5).andExpect(status().is4xxClientError());
        verifyEvaporation(owner, id, 11).andExpect(status().isBadRequest());
        verifyEvaporation(owner, id, 6).andExpect(status().isOk())
                .andExpect(jsonPath("$.data.pendingVerificationLiters").value(4))
                .andExpect(jsonPath("$.data.unexplainedLossLiters").value(209));
        openAlerts("UNVERIFIED_EVAPORATION", "WARNING", 1);

        // The shift closes after the dip and even after the verification: 10,000 - 205 metered + 5 returned = 9,800 expected
        closing(ravi, r1, 1205).andExpect(status().isOk());
        send(get(url), owner, null)
                .andExpect(jsonPath("$.data[0].yesterdayClosingLiters").value(10000))
                .andExpect(jsonPath("$.data[0].meteredSalesLiters").value(205))
                .andExpect(jsonPath("$.data[0].expectedBookStockLiters").value(9800))
                .andExpect(jsonPath("$.data[0].physicalVarianceLiters").value(10))
                .andExpect(jsonPath("$.data[0].verifiedEvaporationLiters").value(6))
                .andExpect(jsonPath("$.data[0].pendingVerificationLiters").value(4))
                .andExpect(jsonPath("$.data[0].unexplainedLossLiters").value(4))
                .andExpect(jsonPath("$.data[0].status").value("PENDING_VERIFICATION"));

        report(ravi, day, 9700, 10).andExpect(status().isBadRequest());
        verifyEvaporation(owner, id, 10).andExpect(jsonPath("$.data.status").value("VERIFIED"));
        openAlerts("UNVERIFIED_EVAPORATION", "WARNING", 0);
        // 10,000 - 205 sold + 5 returned - 10 verified, taken off once although it was verified in two steps
        assertThat(tankVolume()).isEqualByComparingTo("9790");
        verifyEvaporation(owner, id, 10).andExpect(jsonPath("$.data.stockDeductedLiters").value(10));
        assertThat(tankVolume()).isEqualByComparingTo("9790");
        // Accepting less gives the difference back
        verifyEvaporation(owner, id, 7).andExpect(status().isOk());
        assertThat(tankVolume()).isEqualByComparingTo("9793");
    }

    @Test
    void todaysDipSetsTheLevelOnceAndVerifyingItsEvaporationTakesNothingMore() throws Exception {
        LocalDate today = day.plusDays(1);
        String id = idOf(report(owner, today, 9980, 20).andExpect(status().isOk()));
        assertThat(tankVolume()).isEqualByComparingTo("9980");
        send(patch("/retailer/tanks/" + tankId + "/dip"), owner, "{\"currentVolumeLiters\": 12000}").andExpect(status().isOk());
        // Only the evaporation changes, so the morning dip must not undo the later one
        report(owner, today, 9980, 15).andExpect(status().isOk());
        assertThat(tankVolume()).isEqualByComparingTo("12000");
        verifyEvaporation(owner, id, 15).andExpect(status().isOk())
                .andExpect(jsonPath("$.data.stockDeductedLiters").isEmpty());
        assertThat(tankVolume()).isEqualByComparingTo("12000");
        send(get("/retailer/stations/" + stationId + "/dips"), owner, null)
                .andExpect(jsonPath("$.data", hasSize(2)))
                .andExpect(jsonPath("$.data[0].measuredVolumeLiters").value(12000))
                .andExpect(jsonPath("$.data[0].recordedBy").value("Owner"));
        send(get("/retailer/stations/" + stationId + "/tanks/" + tankId + "/ledger"), owner, null)
                .andExpect(jsonPath("$.data[*].movementType", everyItem(is("PHYSICAL_RECONCILIATION"))));
    }

    @Test
    void salesBeforeAMidShiftDipAreNotTakenOffTwice() throws Exception {
        String r1 = idOf(opening(ravi, raviN1, nozzle1, 1000));
        MeterReadingEntity reading = readingRepository.findById(UUID.fromString(r1)).orElseThrow();
        reading.setOpeningCapturedAt(Instant.now().minusSeconds(4 * 3600));
        readingRepository.save(reading);
        send(patch("/retailer/tanks/" + tankId + "/dip"), owner, "{\"currentVolumeLiters\": 9900}").andExpect(status().isOk());
        // The nozzle sold 100 L over four hours and the tank was dipped at the very end of them
        closing(ravi, r1, 1100).andExpect(status().isOk());
        assertThat(tankVolume()).isBetween(new BigDecimal("9899"), new BigDecimal("9900"));
    }

    @Test
    void tankDipNeedsPermissionAndSetsTheTankLevel() throws Exception {
        String body = """
                {"tankId": "%s", "rawDipMm": 1450.5, "measuredVolumeLiters": 9700}""".formatted(tankId);
        send(post("/staff/dips/manual"), ravi, body).andExpect(status().isForbidden());

        send(put("/retailer/staff/" + raviId), owner, "{\"grantTankDip\": true}")
                .andExpect(jsonPath("$.data.hasTankDipPermission").value(true));
        send(post("/auth/login"), null, json("userName", raviPhone, "password", PASSWORD))
                .andExpect(jsonPath("$.data.modules[*].moduleKey", hasItem("TANK_DIP")));
        send(post("/retailer/tanks/" + tankId + "/sensor-reading"), owner, "{\"measuredVolumeLiters\": 10000}")
                .andExpect(status().is2xxSuccessful());
        send(post("/staff/dips/manual"), ravi, body).andExpect(status().isCreated());
        assertThat(tankVolume()).isEqualByComparingTo("9700");

        // Without a sensor the stored sensor reading is not shown or compared
        String comparison = "/retailer/stations/" + stationId + "/dip-comparison";
        send(get(comparison), owner, null).andExpect(jsonPath("$.data[0].manualLiters").value(9700))
                .andExpect(jsonPath("$.data[0].sensorLiters").isEmpty());
        send(put("/retailer/stations/" + stationId + "/operations-settings"), owner, """
                {"authorizedTestingLiters": 5, "dipVarianceToleranceLiters": 100, "sensorEnabled": true}""")
                .andExpect(jsonPath("$.data.sensorEnabled").value(true));
        send(post("/staff/dips/manual"), ravi, body).andExpect(status().isCreated());
        send(get("/retailer/stations/" + stationId + "/dip-comparison"), owner, null)
                .andExpect(jsonPath("$.data[0].varianceLiters").value(-300))
                .andExpect(jsonPath("$.data[0].exceedsTolerance").value(true))
                .andExpect(jsonPath("$.data[0].manualRecordedBy").value("Ravi"));
        ownerNotified("Dip and sensor differ");
        send(get("/retailer/stations/" + stationId + "/tanks/" + tankId + "/sensor-history"), owner, null)
                .andExpect(jsonPath("$.data", hasSize(1)));
    }

    // --- helpers ---

    private void completeMorning(double close1, double close2, double cash) throws Exception {
        String r1 = idOf(opening(ravi, raviN1, nozzle1, 1000).andExpect(status().isCreated()));
        String r2 = idOf(opening(ravi, raviN2, nozzle2, 5000).andExpect(status().isCreated()));
        closing(ravi, r1, close1).andExpect(status().isOk());
        closing(ravi, r2, close2).andExpect(status().isOk());
        send(post("/staff/handovers/submit"), ravi, submitBody(raviN2, cash, 0, 0)).andExpect(status().isOk());
    }

    private String photo(String token, double value) throws Exception {
        return photo(token, value, UUID.randomUUID().toString().getBytes());
    }

    private String photo(String token, double value, byte[] image) throws Exception {
        when(ocrClient.extract(any())).thenReturn(new OcrClient.Result(BigDecimal.valueOf(value), 95, "raw", List.of()));
        return data(send(post("/staff/ocr/extract-meter"), token, json("imageUrl", upload(token, image)))
                .andExpect(status().isOk())).get("extractionId").asText();
    }

    private String twoNozzlePhoto(String token, byte[] image) throws Exception {
        when(ocrClient.extract(any())).thenReturn(new OcrClient.Result(null, 0, "raw", List.of(
                new OcrClient.Reading("Nozzle 1", new BigDecimal("12543.67"), 95),
                new OcrClient.Reading("Nozzle 2", new BigDecimal("11876.23"), 97))));
        return data(send(post("/staff/ocr/extract-meter"), token, json("imageUrl", upload(token, image)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.detectedValue").doesNotExist())).get("extractionId").asText();
    }

    private ResultActions select(String token, String photo, int row) throws Exception {
        return send(post("/staff/ocr/" + photo + "/select"), token, "{\"reading\":" + row + "}");
    }

    private String upload(String token, byte[] image) throws Exception {
        return data(mockMvc.perform(multipart("/files/upload")
                .file(new MockMultipartFile("file", "m.jpg", "image/jpeg", image))
                .header("Authorization", "Bearer " + token)).andExpect(status().isOk())).get("url").asText();
    }

    private ResultActions opening(String token, String assignmentId, String nozzleId, double value) throws Exception {
        return openingWith(token, assignmentId, nozzleId, photo(token, value));
    }

    private ResultActions openingWith(String token, String assignmentId, String nozzleId, String photo) throws Exception {
        return send(post("/staff/readings/opening"), token,
                json("shiftAssignmentId", assignmentId, "dispensingPointId", nozzleId, "ocrExtractionId", photo));
    }

    private ResultActions closing(String token, String readingId, double value) throws Exception {
        return send(post("/staff/readings/closing"), token,
                json("readingId", readingId, "ocrExtractionId", photo(token, value)));
    }

    private ResultActions test(String token, String assignmentId, double before, double after, double returned) throws Exception {
        return send(post("/staff/fuel-testing"), token, """
                {"shiftAssignmentId": "%s", "beforeExtractionId": "%s", "afterExtractionId": "%s",
                 "returnedToTankLiters": %s, "staffExplanation": "5 L calibration test"}
                """.formatted(assignmentId, photo(token, before), photo(token, after), returned));
    }

    private ResultActions typedTest(String assignmentId, double before, double after, double returned, String why) throws Exception {
        return send(post("/staff/fuel-testing"), ravi, """
                {"shiftAssignmentId": "%s", "beforeReadingLiters": %s, "afterReadingLiters": %s,
                 "returnedToTankLiters": %s, "staffExplanation": "%s"}
                """.formatted(assignmentId, before, after, returned, why));
    }

    private ResultActions report(String token, LocalDate date, double dip, double evaporation) throws Exception {
        return send(post("/staff/tanks/" + tankId + "/evaporation"), token, """
                {"businessDate": "%s", "physicalDipLiters": %s, "reportedEvaporationLiters": %s}
                """.formatted(date, dip, evaporation));
    }

    private ResultActions verifyEvaporation(String token, String id, double liters) throws Exception {
        return send(post("/retailer/evaporation/" + id + "/verify"), token,
                "{\"verifiedEvaporationLiters\": " + liters + "}");
    }

    private void openAlerts(String category, String severity, int count) throws Exception {
        JsonNode alerts = data(send(get("/retailer/alerts?resolved=false"), owner, null));
        int found = 0;
        for (JsonNode alert : alerts) {
            if (category.equals(alert.path("category").asText()) && severity.equals(alert.get("severity").asText())) {
                found++;
            }
        }
        assertThat(found).isEqualTo(count);
    }

    private String submitBody(String assignmentId, double cash, double upi, double card) {
        return """
                {"shiftAssignmentId": "%s", "payment": {"cashAmount": %s, "upiAmount": %s, "cardAmount": %s}}
                """.formatted(assignmentId, BigDecimal.valueOf(cash), BigDecimal.valueOf(upi), BigDecimal.valueOf(card));
    }

    private ResultActions verify(String token, String handoverId, String action, String photo, String reason) throws Exception {
        return send(post("/staff/handovers/" + handoverId + "/verify"), token,
                json("action", action, "ocrExtractionId", photo, "reason", reason));
    }

    private ResultActions requestEdit(String token, String readingId, double closing, String evidence) throws Exception {
        return send(post("/staff/readings/" + readingId + "/edit-requests"), token,
                json("proposedClosingLiters", closing, "reason", "Glare on the last digit", "evidenceImageUrl", evidence));
    }

    private ResultActions requestOpeningEdit(String readingId, double opening) throws Exception {
        return send(post("/staff/readings/" + readingId + "/edit-requests"), ravi,
                json("proposedOpeningLiters", opening, "reason", "Glare", "evidenceImageUrl", "/uploads/e.jpg"));
    }

    private ResultActions apply(String token, String readingId, double closing) throws Exception {
        return send(patch("/staff/readings/" + readingId + "/correction"), token, json("correctedClosingLiters", closing));
    }

    private ResultActions applyOpening(String readingId, double opening) throws Exception {
        return send(patch("/staff/readings/" + readingId + "/correction"), ravi, json("correctedOpeningLiters", opening));
    }

    private void editState(String readingId, String requestStatus, boolean canRequest, boolean canEdit) throws Exception {
        assertEditState(readingId, 1, requestStatus, canRequest, canEdit);
    }

    private void openingEditState(String readingId, String requestStatus, boolean canRequest, boolean canEdit) throws Exception {
        assertEditState(readingId, 0, requestStatus, canRequest, canEdit);
    }

    private void assertEditState(String readingId, int index, String status, boolean canRequest, boolean canEdit) throws Exception {
        JsonNode state = data(send(get("/staff/readings/" + readingId + "/edit-status"), ravi, null)).get(index);
        assertThat(state.get("requestStatus").asText()).isEqualTo(status);
        assertThat(state.get("canRequestEdit").asBoolean()).isEqualTo(canRequest);
        assertThat(state.get("canEdit").asBoolean()).isEqualTo(canEdit);
    }

    private JsonNode duty(String token) throws Exception {
        return data(send(get("/staff/my-duty"), token, null).andExpect(status().isOk())).get("duty");
    }

    private JsonNode stationDuties() throws Exception {
        return data(send(get("/retailer/stations/" + stationId + "/duties?date=" + day), owner, null));
    }

    private static JsonNode nozzle(JsonNode duties, String staffName, String nozzleId) {
        for (JsonNode duty : duties) {
            for (JsonNode pump : duty.get("pumps")) {
                for (JsonNode nozzle : pump.get("nozzles")) {
                    if (duty.get("staffName").asText().equals(staffName) && nozzle.get("dispensingPointId").asText().equals(nozzleId)) {
                        return nozzle;
                    }
                }
            }
        }
        throw new AssertionError("Nozzle not in duties");
    }

    private void ownerNotified(String title) throws Exception {
        send(get("/notifications"), owner, null).andExpect(jsonPath("$.data.items[*].title", hasItem(title)));
    }

    private BigDecimal tankVolume() {
        return tankRepository.findById(UUID.fromString(tankId)).orElseThrow().getCurrentVolumeLiters();
    }

    private JsonNode roster(String shiftId, String staffId, String... nozzles) throws Exception {
        return data(send(post("/retailer/shifts/assignments/bulk"), owner, """
                {"stationId": "%s", "shiftConfigId": "%s", "staffProfileId": "%s", "shiftDate": "%s",
                 "dispensingPointIds": ["%s"]}
                """.formatted(stationId, shiftId, staffId, day, String.join("\",\"", nozzles))).andExpect(status().isCreated()));
    }

    private ResultActions changeStatus(String assignmentId, String status) throws Exception {
        return send(patch("/retailer/shifts/assignments/" + assignmentId + "/status?status=" + status), owner, null);
    }

    private void setPrice(double price) throws Exception {
        send(post("/retailer/stations/" + stationId + "/fuel-prices"), owner,
                json("fuelType", "DIESEL", "pricePerLiter", price)).andExpect(status().isCreated());
    }

    private String json(Object... pairs) throws Exception {
        var node = objectMapper.createObjectNode();
        for (int i = 0; i < pairs.length; i += 2) {
            node.set((String) pairs[i], objectMapper.valueToTree(pairs[i + 1]));
        }
        return objectMapper.writeValueAsString(node);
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

    private String idOf(ResultActions result) throws Exception {
        return data(result).get("id").asText();
    }

    private String login(String userName) throws Exception {
        return data(send(post("/auth/login"), null, json("userName", userName, "password", PASSWORD))
                .andExpect(status().isOk())).get("accessToken").asText();
    }

    private String newRetailer(String suffix) throws Exception {
        send(post("/distributor/retailers"), distributorToken(), json("ownerName", "Owner", "businessName", "Fuels " + suffix,
                "email", "owner." + suffix + "@fuels.in", "subscriptionPlan", "GOLD", "initialPassword", PASSWORD))
                .andExpect(status().isCreated());
        return login("owner." + suffix + "@fuels.in");
    }

    private JsonNode newStation() throws Exception {
        String retailerId = userRepository.findByEmailIgnoreCaseAndTenantIdAndIsDeletedFalse(
                "owner." + key + "@fuels.in", AppConstants.DEFAULT_TENANT_ID).orElseThrow().getRetailerId().toString();
        return data(send(post("/retailer/stations"), owner, """
                {"retailerId": "%s", "name": "Station", "stationCode": "SP-%s", "city": "Vijayawada",
                 "tanks": [{"tankName": "Main", "fuelType": "DIESEL", "currentVolumeLiters": 10000,
                            "capacityLiters": 25000, "minSafeBufferLiters": 2000, "avgDailySalesLiters": 1500}]}
                """.formatted(retailerId, key)).andExpect(status().isCreated()));
    }

    private String newTank(String fuelType) {
        FuelTankEntity main = tankRepository.findById(UUID.fromString(tankId)).orElseThrow();
        return tankRepository.save(FuelTankEntity.builder().station(main.getStation()).tankName(fuelType)
                .fuelType(org.enggis.fuelcast.service.enums.FuelType.valueOf(fuelType))
                .currentVolumeLiters(BigDecimal.valueOf(5000)).capacityLiters(BigDecimal.valueOf(10000))
                .minSafeBufferLiters(BigDecimal.valueOf(500)).avgDailySalesLiters(BigDecimal.valueOf(100))
                .tenantId(main.getTenantId()).build()).getId().toString();
    }

    private String newNozzle(String code, double totalizer) throws Exception {
        return newNozzle(code, totalizer, tankId);
    }

    private String newNozzle(String code, double totalizer, String tank) throws Exception {
        return idOf(send(post("/retailer/stations/" + stationId + "/dispensing-points"), owner,
                json("tankId", tank, "pointCode", code, "name", "Nozzle " + code, "dispensingUnitName", "Pump 01",
                        "initialTotalizerLiters", totalizer)).andExpect(status().isCreated()));
    }

    private String newStaff(String firstName, String phone, boolean dip) throws Exception {
        return idOf(send(post("/retailer/staff"), owner, json("stationId", stationId, "firstName", firstName,
                "email", firstName.toLowerCase() + "." + key + "@fuels.in", "phoneNumber", phone,
                "employeeCode", firstName + key, "initialPassword", PASSWORD, "grantTankDip", dip))
                .andExpect(status().isCreated()));
    }

    private String newShift(String name, String type, String start, String end) throws Exception {
        return idOf(send(post("/retailer/stations/" + stationId + "/shifts/configs"), owner,
                json("name", name, "shiftType", type, "startTime", start, "endTime", end)).andExpect(status().isCreated()));
    }

    private String distributorToken() throws Exception {
        String email = "portal.dist@krishnapetroleum.in";
        String tenantId = AppConstants.DEFAULT_TENANT_ID;
        if (!userRepository.existsByEmailIgnoreCaseAndTenantIdAndIsDeletedFalse(email, tenantId)) {
            RoleEntity role = roleRepository.findByNameIgnoreCaseAndTenantIdAndIsDeletedFalse(
                    AppConstants.ROLE_DISTRIBUTOR, tenantId).orElseThrow();
            DistributorEntity distributor = distributorRepository.save(DistributorEntity.builder()
                    .name("Portal Logistics").code("PRT-DIST-01").region("Vijayawada").contactPerson("Anil")
                    .phoneNumber("+91 98480 44444").email(email).isActive(true).tenantId(tenantId).build());
            UserEntity user = userRepository.save(UserEntity.builder().firstName("Anil").lastName("V").email(email)
                    .role(role).distributorId(distributor.getId()).isActive(true).tenantId(tenantId).build());
            userAuthRepository.save(UserAuthEntity.builder().userName(email).firstName("Anil").lastName("V")
                    .encodedPassword(passwordEncoder.encode(PASSWORD)).user(user).roleEntity(role)
                    .isActivated(true).isActive(true).tenantId(tenantId).build());
        }
        return login(email);
    }
}
