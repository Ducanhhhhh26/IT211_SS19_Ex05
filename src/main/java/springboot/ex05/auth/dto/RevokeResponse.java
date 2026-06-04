package springboot.ex05.auth.dto;

public record RevokeResponse(
        String username,
        long newTokenVersion,
        String message) {
}
