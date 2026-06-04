package springboot.ex05.security;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.web.AuthenticationEntryPoint;
import springboot.ex05.error.ApiErrorWriter;
import springboot.ex05.error.ApiException;

public class JwtAuthenticationEntryPoint implements AuthenticationEntryPoint {

    @Override
    public void commence(HttpServletRequest request, HttpServletResponse response, AuthenticationException authException) throws IOException {
        Throwable cause = authException.getCause();
        if (cause instanceof ApiException apiException) {
            ApiErrorWriter.write(request, response, apiException.getStatus(), apiException.getCode(), apiException.getMessage());
            return;
        }
        ApiErrorWriter.write(request, response, HttpStatus.UNAUTHORIZED, "AUTH_REQUIRED", "Cần đăng nhập để truy cập tài nguyên này.");
    }
}
