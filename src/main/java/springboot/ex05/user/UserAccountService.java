package springboot.ex05.user;

import java.util.function.Supplier;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import springboot.ex05.error.ApiException;

@Service
public class UserAccountService {

    private final UserAccountRepository userAccountRepository;
    private final PasswordEncoder passwordEncoder;

    public UserAccountService(UserAccountRepository userAccountRepository, PasswordEncoder passwordEncoder) {
        this.userAccountRepository = userAccountRepository;
        this.passwordEncoder = passwordEncoder;
    }

    @Transactional(readOnly = true)
    public UserAccount requireByUsername(String username) {
        return userAccountRepository.findByUsername(username)
                .orElseThrow(userNotFound(username));
    }

    @Transactional(readOnly = true)
    public void verifyPassword(UserAccount user, String rawPassword) {
        if (!passwordEncoder.matches(rawPassword, user.getPasswordHash())) {
            throw new ApiException(HttpStatus.UNAUTHORIZED, "BAD_CREDENTIALS", "Sai tài khoản hoặc mật khẩu.");
        }
    }

    private Supplier<ApiException> userNotFound(String username) {
        return () -> new ApiException(HttpStatus.UNAUTHORIZED, "USER_NOT_FOUND", "Tài khoản " + username + " không tồn tại.");
    }
}
