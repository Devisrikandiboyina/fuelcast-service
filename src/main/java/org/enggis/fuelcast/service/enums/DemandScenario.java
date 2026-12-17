package org.enggis.fuelcast.service.enums;

public enum DemandScenario {
    WEEKDAY(1.0),
    WEEKEND(1.28),
    FESTIVAL(1.48),
    HARVEST_TRACTOR(1.35);

    private final double multiplier;

    DemandScenario(double multiplier) {
        this.multiplier = multiplier;
    }

    public double getMultiplier() {
        return multiplier;
    }
}

