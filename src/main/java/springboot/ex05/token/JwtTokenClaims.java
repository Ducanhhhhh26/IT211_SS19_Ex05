package springboot.ex05.token;

import java.time.Instant;

public record JwtTokenClaims(
        TokenType tokenType,
        String jti,
        String username,
        Long userId,
        long tokenVersion,
        Instant issuedAt,
        Instant expiresAt) {
}
