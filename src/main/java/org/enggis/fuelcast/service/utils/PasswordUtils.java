package org.enggis.fuelcast.service.utils;

import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.security.SecureRandom;

public final class PasswordUtils {

    private static final SecureRandom RANDOM = new SecureRandom();
    private static final PasswordEncoder PASSWORD_ENCODER = new BCryptPasswordEncoder();
    private static final String[] PREFIXES = {"Golden", "Silver", "Bronze", "Platinum", "Diamond"};

    private PasswordUtils() {
        throw new UnsupportedOperationException("This class cannot be instantiated");
    }

    public static String generateTemporaryPassword() {
        return PREFIXES[RANDOM.nextInt(PREFIXES.length)] + "@" + (1000 + RANDOM.nextInt(9000));
    }

    public static String hashPassword(String password) {
        return PASSWORD_ENCODER.encode(password);
    }

    public static boolean verifyPassword(String rawPassword, String encodedPassword) {
        return PASSWORD_ENCODER.matches(rawPassword, encodedPassword);
    }
}

