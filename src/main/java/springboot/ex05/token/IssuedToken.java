package springboot.ex05.token;

public record IssuedToken(String token, JwtTokenClaims claims) {
}
