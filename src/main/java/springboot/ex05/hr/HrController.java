package springboot.ex05.hr;

import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import springboot.ex05.security.UserPrincipal;

@RestController
@RequestMapping("/api/hr")
public class HrController {

    @GetMapping("/me")
    public HrProfileResponse me(@AuthenticationPrincipal UserPrincipal principal) {
        return new HrProfileResponse(principal.username(), principal.fullName(), principal.role().name());
    }
}
