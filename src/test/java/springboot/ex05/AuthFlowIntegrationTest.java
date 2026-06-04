package springboot.ex05;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.Instant;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;
import springboot.ex05.auth.dto.AuthResponse;
import springboot.ex05.token.JwtTokenService;
import springboot.ex05.user.UserAccount;
import springboot.ex05.user.UserAccountRepository;

@SpringBootTest(properties = {
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "spring.main.allow-bean-definition-overriding=true"
})
@DirtiesContext(classMode = DirtiesContext.ClassMode.BEFORE_EACH_TEST_METHOD)
class AuthFlowIntegrationTest {

    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private UserAccountRepository userAccountRepository;

    @Autowired
    private JwtTokenService jwtTokenService;

    @Autowired
    private WebApplicationContext context;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
    }

    @Test
    void loginAndAccessProtectedEndpoint() throws Exception {
        AuthResponse authResponse = login("employee", "employee123");

        mockMvc.perform(get("/api/hr/me")
                        .header("Authorization", "Bearer " + authResponse.accessToken()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.username").value("employee"))
                .andExpect(jsonPath("$.role").value("EMPLOYEE"));
    }

    @Test
    void adminRevokeInvalidatesAccessAndRefreshTokens() throws Exception {
        AuthResponse employeeAuth = login("employee", "employee123");
        AuthResponse adminAuth = login("admin", "admin123");

        mockMvc.perform(post("/api/admin/users/employee/revoke")
                        .header("Authorization", "Bearer " + adminAuth.accessToken()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.username").value("employee"));

        mockMvc.perform(get("/api/hr/me")
                        .header("Authorization", "Bearer " + employeeAuth.accessToken()))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("TOKEN_REVOKED"));

        mockMvc.perform(post("/api/auth/refresh")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("refreshToken", employeeAuth.refreshToken()))))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").exists());
    }

    @Test
    void malformedTokenIsRejected() throws Exception {
        mockMvc.perform(get("/api/hr/me")
                        .header("Authorization", "Bearer abc.def"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("TOKEN_FORMAT_INVALID"));
    }

    @Test
    void expiredAccessTokenIsRejected() throws Exception {
        UserAccount employee = userAccountRepository.findByUsername("employee").orElseThrow();
        String expiredToken = jwtTokenService.issueAccessToken(employee, Instant.now().minusSeconds(3600));

        mockMvc.perform(get("/api/hr/me")
                        .header("Authorization", "Bearer " + expiredToken))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("TOKEN_EXPIRED"));
    }

    private AuthResponse login(String username, String password) throws Exception {
        String payload = objectMapper.writeValueAsString(Map.of(
                "username", username,
                "password", password));

        String response = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(payload))
                .andExpect(status().isOk())
                .andReturn()
                .getResponse()
                .getContentAsString();

        return objectMapper.readValue(response, AuthResponse.class);
    }
}
