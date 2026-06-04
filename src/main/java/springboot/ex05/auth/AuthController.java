package springboot.ex05.auth;

import jakarta.validation.Valid;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import springboot.ex05.auth.dto.AuthResponse;
import springboot.ex05.auth.dto.LoginRequest;
import springboot.ex05.auth.dto.RefreshRequest;
import springboot.ex05.auth.dto.RevokeResponse;

@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private final AuthService authService;

    public AuthController(AuthService authService) {
        this.authService = authService;
    }

    @PostMapping("/login")
    public AuthResponse login(@Valid @RequestBody LoginRequest request) {
        return authService.login(request);
    }

    @PostMapping("/refresh")
    public AuthResponse refresh(@Valid @RequestBody RefreshRequest request) {
        return authService.refresh(request);
    }

    @PostMapping("/revoke")
    public RevokeResponse revoke(Authentication authentication) {
        return authService.revokeCurrent(authentication);
    }
}
