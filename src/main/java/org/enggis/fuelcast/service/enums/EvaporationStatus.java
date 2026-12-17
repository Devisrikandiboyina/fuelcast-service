package org.enggis.fuelcast.service.enums;

public enum EvaporationStatus {
    VERIFIED,
    PENDING_VERIFICATION,
    /** Nothing is waiting to be verified, but fuel is still missing or could not be compared. */
    ATTENTION_REQUIRED
}
