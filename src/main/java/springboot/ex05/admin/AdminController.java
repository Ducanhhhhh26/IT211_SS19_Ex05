package springboot.ex05.admin;

import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import springboot.ex05.auth.AuthService;
import springboot.ex05.auth.dto.RevokeResponse;

@RestController
@RequestMapping("/api/admin")
public class AdminController {

    private final AuthService authService;

    public AdminController(AuthService authService) {
        this.authService = authService;
    }

    @PostMapping("/users/{username}/revoke")
    public RevokeResponse revoke(@PathVariable String username) {
        return authService.revokeUserByUsername(username);
    }
}
