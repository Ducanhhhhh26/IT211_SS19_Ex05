package springboot.ex05.config;

import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.crypto.password.PasswordEncoder;
import springboot.ex05.user.UserAccount;
import springboot.ex05.user.UserAccountRepository;
import springboot.ex05.user.UserRole;

@Configuration
public class DataInitializer {

    @Bean
    CommandLineRunner seedUsers(UserAccountRepository userAccountRepository, PasswordEncoder passwordEncoder) {
        return args -> {
            if (userAccountRepository.findByUsername("admin").isEmpty()) {
                userAccountRepository.save(createUser(
                        "admin",
                        "System Administrator",
                        "admin123",
                        UserRole.ADMIN,
                        passwordEncoder));
            }
            if (userAccountRepository.findByUsername("employee").isEmpty()) {
                userAccountRepository.save(createUser(
                        "employee",
                        "Nguyen Van Employee",
                        "employee123",
                        UserRole.EMPLOYEE,
                        passwordEncoder));
            }
        };
    }

    private UserAccount createUser(
            String username,
            String fullName,
            String rawPassword,
            UserRole role,
            PasswordEncoder passwordEncoder) {
        UserAccount user = new UserAccount();
        user.setUsername(username);
        user.setFullName(fullName);
        user.setPasswordHash(passwordEncoder.encode(rawPassword));
        user.setRole(role);
        user.setEnabled(true);
        return user;
    }
}
