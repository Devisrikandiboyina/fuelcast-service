package org.enggis.fuelcast.service.config;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtParser;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.io.Decoders;
import io.jsonwebtoken.security.Keys;
import jakarta.annotation.PostConstruct;
import org.enggis.fuelcast.service.entity.UserAuthEntity;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import javax.crypto.SecretKey;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.Date;
import java.util.HashMap;
import java.util.Map;
import java.util.function.Function;

@Service
public class JwtService {

    public static final String REQUEST_ATTR_CLAIMS = "FUELCAST_PARSED_JWT_CLAIMS";

    @Value("${fuelcast.app.jwtSecret}")
    private String secretKey;

    @Value("${fuelcast.app.jwtExpirationMs:3600000}")
    private long jwtExpiration;

    @Value("${fuelcast.app.jwtRefreshExpirationMs:604800000}")
    private long refreshExpiration;

    private volatile SecretKey cachedSecretKey;
    private volatile JwtParser cachedJwtParser;
    private final SecureRandom secureRandom = new SecureRandom();

    @PostConstruct
    private void init() {
        SecretKey key = Keys.hmacShaKeyFor(Decoders.BASE64.decode(secretKey));
        this.cachedSecretKey = key;
        this.cachedJwtParser = Jwts.parser().verifyWith(key).build();
    }

    public SecretKey getSignInKey() {
        SecretKey key = cachedSecretKey;
        if (key == null) {
            key = Keys.hmacShaKeyFor(Decoders.BASE64.decode(secretKey));
            this.cachedSecretKey = key;
            this.cachedJwtParser = Jwts.parser().verifyWith(key).build();
        }
        return key;
    }

    private JwtParser getJwtParser() {
        JwtParser parser = cachedJwtParser;
        if (parser == null) {
            SecretKey key = getSignInKey();
            parser = Jwts.parser().verifyWith(key).build();
            this.cachedJwtParser = parser;
        }
        return parser;
    }

    public TokenClaims extractAllTokenClaims(String token) {
        Claims claims = extractAllClaims(token);
        String userIdStr = claims.get("userId") != null ? claims.get("userId").toString() : null;
        String tenantIdStr = claims.get("tenantId") != null ? claims.get("tenantId").toString() : null;
        String roleStr = claims.get("role") != null ? claims.get("role").toString() : null;
        return new TokenClaims(
                claims.getSubject(),
                userIdStr,
                tenantIdStr,
                roleStr,
                claims.getExpiration(),
                claims
        );
    }

    public record TokenClaims(
            String username,
            String userId,
            String tenantId,
            String role,
            Date expiration,
            Claims rawClaims
    ) {
        public boolean isExpired() {
            return expiration != null && expiration.before(new Date());
        }
    }

    public String extractUsername(String token) {
        return extractClaim(token, Claims::getSubject);
    }

    public <T> T extractClaim(String token, Function<Claims, T> claimsResolver) {
        final Claims claims = extractAllClaims(token);
        return claimsResolver.apply(claims);
    }

    public Claims extractAllClaims(String token) {
        return getJwtParser().parseSignedClaims(token).getPayload();
    }

    public boolean isTokenValid(String token, UserAuthEntity userDetails) {
        try {
            Claims claims = extractAllClaims(token);
            return userDetails != null
                    && userDetails.getUsername().equals(claims.getSubject())
                    && "access".equals(claims.get("type", String.class))
                    && claims.getExpiration().after(new Date());
        } catch (Exception ex) {
            return false;
        }
    }

    public String generateToken(UserAuthEntity userDetails) {
        if (userDetails == null) {
            throw new IllegalArgumentException("UserDetails cannot be null");
        }
        Map<String, Object> claims = new HashMap<>();
        claims.put("type", "access");
        return buildToken(claims, userDetails, jwtExpiration);
    }

    public String generateRefreshToken(UserAuthEntity userDetails) {
        if (userDetails == null) {
            throw new IllegalArgumentException("UserDetails cannot be null");
        }
        byte[] randomBytes = new byte[32];
        secureRandom.nextBytes(randomBytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(randomBytes);
    }

    private String buildToken(Map<String, Object> extraClaims, UserAuthEntity userDetails, long expiration) {
        if (userDetails.getUser() != null) {
            extraClaims.put("userId", userDetails.getUser().getId());
            if (userDetails.getUser().getDistributorId() != null) {
                extraClaims.put("distributorId", userDetails.getUser().getDistributorId());
            }
            if (userDetails.getUser().getRetailerId() != null) {
                extraClaims.put("retailerId", userDetails.getUser().getRetailerId());
            }
        }
        if (userDetails.getTenantId() != null) {
            extraClaims.put("tenantId", userDetails.getTenantId());
        }
        if (userDetails.getRoleEntity() != null) {
            extraClaims.put("role", userDetails.getRoleEntity().getName());
        }

        return Jwts.builder()
                .claims(extraClaims)
                .subject(userDetails.getUsername())
                .issuedAt(new Date(System.currentTimeMillis()))
                .expiration(new Date(System.currentTimeMillis() + expiration))
                .signWith(getSignInKey())
                .compact();
    }
}

