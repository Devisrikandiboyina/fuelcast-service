package org.enggis.fuelcast.service.service;

import org.enggis.fuelcast.service.dto.request.*;
import org.enggis.fuelcast.service.dto.response.CorrectionRequestResponse;
import org.enggis.fuelcast.service.dto.response.MeterReadingResponse;
import org.enggis.fuelcast.service.dto.response.ReadingEditState;
import org.enggis.fuelcast.service.enums.CorrectionStatus;

import java.util.List;
import java.util.UUID;

public interface MeterReadingService {
    MeterReadingResponse captureOpeningReading(OpeningReadingRequest request);
    MeterReadingResponse captureClosingReading(ClosingReadingRequest request);
    List<MeterReadingResponse> getReadings(UUID stationId);
    List<MeterReadingResponse> getMyReadings();

    CorrectionRequestResponse requestCorrection(UUID readingId, CreateCorrectionRequest request);
    List<CorrectionRequestResponse> getCorrectionRequests(UUID stationId, CorrectionStatus status);
    CorrectionRequestResponse reviewCorrection(UUID correctionId, ReviewCorrectionRequest request);
    MeterReadingResponse applyApprovedRevision(UUID readingId, ReadingRevisionRequest request);
    List<CorrectionRequestResponse> getMyCorrectionRequests();
    List<CorrectionRequestResponse> getRetailerCorrectionRequests(CorrectionStatus status);
    CorrectionRequestResponse getCorrectionRequest(UUID correctionId);
    List<ReadingEditState> getEditStatus(UUID readingId);
}
