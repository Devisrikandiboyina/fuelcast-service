package org.enggis.fuelcast.service.constants;

public final class ErrorMessages {

    private ErrorMessages() {
    }

    public static final String USER_ALREADY_EXISTS_WITH_EMAIL = "User already exists with email: ";
    public static final String USER_ALREADY_EXISTS_WITH_PHONE_NUMBER = "User already exists with phone number: ";
    public static final String USER_NOT_FOUND = "User not found";
    public static final String USER_NOT_FOUND_WITH_ID = "User not found with id: ";
    public static final String USER_NOT_FOUND_FOR_EMAIL = "User not found for email: ";
    public static final String ROLE_NOT_FOUND_WITH_ID = "Role not found with id: ";
    public static final String ROLE_ALREADY_EXISTS_WITH_NAME = "Role already exists with name: ";
    public static final String MODULE_NOT_FOUND_WITH_ID = "Module not found with id: ";
    public static final String PERMISSION_NOT_FOUND_WITH_ID = "Permission not found with id: ";
    public static final String INVALID_PASSWORD = "Invalid credentials provided";
    public static final String PASSWORD_MISMATCH_OR_EMPTY = "Password mismatch or empty";
    public static final String INVALID_OTP = "Invalid or expired OTP";
    public static final String TENANT_ID_REQUIRED = "Tenant ID is mandatory for this request";
    public static final String ACCESS_DENIED_OWNERSHIP = "You do not have permission to access this resource";
}

