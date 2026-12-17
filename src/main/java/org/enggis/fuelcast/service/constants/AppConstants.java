package org.enggis.fuelcast.service.constants;

public final class AppConstants {

    private AppConstants() {
    }

    public static final String DEFAULT_TENANT_ID = "FUELCAST_DEFAULT";

    public static final String HEADER_TENANT_ID = "X-Tenant-Id";
    public static final String HEADER_DISTRIBUTOR_ID = "X-Distributor-Id";
    public static final String HEADER_RETAILER_ID = "X-Retailer-Id";

    public static final String ROLE_ADMIN = "ADMIN";
    public static final String ROLE_DISTRIBUTOR = "DISTRIBUTOR";
    public static final String ROLE_RETAILER = "RETAILER";
    public static final String ROLE_STAFF = "STAFF";
}

