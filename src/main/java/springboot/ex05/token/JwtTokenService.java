package springboot.ex05.token;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import springboot.ex05.config.JwtProperties;
import springboot.ex05.error.ApiException;
import springboot.ex05.user.UserAccount;

@Service
public class JwtTokenService {

    private static final String HMAC_ALGORITHM = "HmacSHA256";
    private static final Base64.Encoder BASE64_URL_ENCODER = Base64.getUrlEncoder().withoutPadding();
    private static final Base64.Decoder BASE64_URL_DECODER = Base64.getUrlDecoder();
    private static final TypeReference<Map<String, Object>> MAP_TYPE = new TypeReference<>() {
    };

    private final JwtProperties properties;
    private final Clock clock;
    private final ObjectMapper objectMapper;
    private final SecretKeySpec secretKey;

    public JwtTokenService(JwtProperties properties, Clock clock, ObjectMapper objectMapper) {
        this.properties = properties;
        this.clock = clock;
        this.objectMapper = objectMapper;
        byte[] secretBytes = properties.secret().getBytes(StandardCharsets.UTF_8);
        if (secretBytes.length < 32) {
            throw new IllegalStateException("JWT secret must be at least 32 bytes long.");
        }
        this.secretKey = new SecretKeySpec(secretBytes, HMAC_ALGORITHM);
    }

    public String issueAccessToken(UserAccount user) {
        return issueAccessToken(user, clock.instant());
    }

    public String issueAccessToken(UserAccount user, Instant issuedAt) {
        return issueToken(user, TokenType.ACCESS, issuedAt, properties.accessTokenExpiration()).token();
    }

    public String issueRefreshToken(UserAccount user) {
        return issueRefreshToken(user, clock.instant());
    }

    public String issueRefreshToken(UserAccount user, Instant issuedAt) {
        return issueToken(user, TokenType.REFRESH, issuedAt, properties.refreshTokenExpiration()).token();
    }

    public IssuedToken issueToken(UserAccount user, TokenType tokenType, Instant issuedAt, Duration ttl) {
        Instant expiresAt = issuedAt.plus(ttl);
        String jti = UUID.randomUUID().toString();
        JwtTokenClaims claims = new JwtTokenClaims(
                tokenType,
                jti,
                user.getUsername(),
                user.getId(),
                user.getTokenVersion(),
                issuedAt,
                expiresAt);

        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("typ", "JWT");
        payload.put("sub", user.getUsername());
        payload.put("uid", user.getId());
        payload.put("ver", user.getTokenVersion());
        payload.put("jti", jti);
        payload.put("tokenType", tokenType.name());
        payload.put("iat", issuedAt.getEpochSecond());
        payload.put("exp", expiresAt.getEpochSecond());

        try {
            String headerJson = objectMapper.writeValueAsString(Map.of("alg", "HS256", "typ", "JWT"));
            String payloadJson = objectMapper.writeValueAsString(payload);
            String header = BASE64_URL_ENCODER.encodeToString(headerJson.getBytes(StandardCharsets.UTF_8));
            String body = BASE64_URL_ENCODER.encodeToString(payloadJson.getBytes(StandardCharsets.UTF_8));
            String signature = sign(header + "." + body);
            return new IssuedToken(header + "." + body + "." + signature, claims);
        } catch (Exception ex) {
            throw new ApiException(HttpStatus.INTERNAL_SERVER_ERROR, "TOKEN_ENCODING_FAILED", "Không thể tạo token.");
        }
    }

    public JwtTokenClaims parseAndValidate(String rawToken, TokenType expectedType) {
        if (rawToken == null || rawToken.isBlank()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "TOKEN_MISSING", "Token không được để trống.");
        }

        String[] parts = rawToken.split("\\.");
        if (parts.length != 3) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "TOKEN_FORMAT_INVALID", "Token không đúng định dạng.");
        }

        verifySignature(parts[0], parts[1], parts[2]);

        Map<String, Object> claims = decodeClaims(parts[1]);
        JwtTokenClaims parsed = toClaims(claims);

        if (parsed.tokenType() != expectedType) {
            throw new ApiException(HttpStatus.UNAUTHORIZED, "TOKEN_TYPE_INVALID", "Token không đúng loại.");
        }
        if (clock.instant().isAfter(parsed.expiresAt())) {
            throw new ApiException(HttpStatus.UNAUTHORIZED, "TOKEN_EXPIRED", "Token đã hết hạn.");
        }
        return parsed;
    }

    public String hashToken(String token) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] hash = digest.digest(token.getBytes(StandardCharsets.UTF_8));
            return toHex(hash);
        } catch (NoSuchAlgorithmException ex) {
            throw new ApiException(HttpStatus.INTERNAL_SERVER_ERROR, "HASH_FAILED", "Không thể băm token.");
        }
    }

    private Map<String, Object> decodeClaims(String body) {
        try {
            byte[] bytes = BASE64_URL_DECODER.decode(body);
            return objectMapper.readValue(bytes, MAP_TYPE);
        } catch (Exception ex) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "TOKEN_PAYLOAD_INVALID", "Token bị lỗi dữ liệu.");
        }
    }

    private JwtTokenClaims toClaims(Map<String, Object> claims) {
        try {
            String tokenType = String.valueOf(claims.get("tokenType"));
            String jti = String.valueOf(claims.get("jti"));
            String username = String.valueOf(claims.get("sub"));
            Long userId = ((Number) claims.get("uid")).longValue();
            long version = ((Number) claims.get("ver")).longValue();
            Instant issuedAt = Instant.ofEpochSecond(((Number) claims.get("iat")).longValue());
            Instant expiresAt = Instant.ofEpochSecond(((Number) claims.get("exp")).longValue());
            return new JwtTokenClaims(TokenType.valueOf(tokenType), jti, username, userId, version, issuedAt, expiresAt);
        } catch (Exception ex) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "TOKEN_CLAIMS_INVALID", "Token thiếu thông tin bắt buộc.");
        }
    }

    private void verifySignature(String header, String body, String signature) {
        try {
            String signingInput = header + "." + body;
            String expectedSignature = sign(signingInput);
            if (!MessageDigest.isEqual(
                    expectedSignature.getBytes(StandardCharsets.UTF_8),
                    signature.getBytes(StandardCharsets.UTF_8))) {
                throw new ApiException(HttpStatus.UNAUTHORIZED, "TOKEN_SIGNATURE_INVALID", "Chữ ký token không hợp lệ.");
            }
        } catch (ApiException ex) {
            throw ex;
        } catch (Exception ex) {
            throw new ApiException(HttpStatus.UNAUTHORIZED, "TOKEN_SIGNATURE_INVALID", "Chữ ký token không hợp lệ.");
        }
    }

    private String sign(String signingInput) {
        try {
            Mac mac = Mac.getInstance(HMAC_ALGORITHM);
            mac.init(secretKey);
            byte[] signature = mac.doFinal(signingInput.getBytes(StandardCharsets.UTF_8));
            return BASE64_URL_ENCODER.encodeToString(signature);
        } catch (Exception ex) {
            throw new ApiException(HttpStatus.INTERNAL_SERVER_ERROR, "TOKEN_SIGNING_FAILED", "Không thể ký token.");
        }
    }

    private String toHex(byte[] bytes) {
        StringBuilder builder = new StringBuilder(bytes.length * 2);
        for (byte value : bytes) {
            builder.append(String.format("%02x", value));
        }
        return builder.toString();
    }
}
