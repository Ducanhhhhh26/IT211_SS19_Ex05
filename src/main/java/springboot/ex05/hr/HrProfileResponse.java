package springboot.ex05.hr;

public record HrProfileResponse(
        String username,
        String fullName,
        String role) {
}
