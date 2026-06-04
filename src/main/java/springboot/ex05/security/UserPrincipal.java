package springboot.ex05.security;

import springboot.ex05.user.UserRole;

public record UserPrincipal(Long id, String username, String fullName, UserRole role, long tokenVersion) {
}
