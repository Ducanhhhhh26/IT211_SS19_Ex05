package springboot.ex05.security;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.List;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;
import springboot.ex05.error.ApiException;
import springboot.ex05.token.JwtTokenClaims;
import springboot.ex05.token.JwtTokenService;
import springboot.ex05.token.TokenType;
import springboot.ex05.user.UserAccount;
import springboot.ex05.user.UserAccountRepository;

@Component
public class JwtAuthenticationFilter extends OncePerRequestFilter {

    private final JwtTokenService tokenService;
    private final UserAccountRepository userAccountRepository;
    private final AuthenticationEntryPoint authenticationEntryPoint;

    public JwtAuthenticationFilter(
            JwtTokenService tokenService,
            UserAccountRepository userAccountRepository,
            AuthenticationEntryPoint authenticationEntryPoint) {
        this.tokenService = tokenService;
        this.userAccountRepository = userAccountRepository;
        this.authenticationEntryPoint = authenticationEntryPoint;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain filterChain)
            throws ServletException, IOException {

        String authorization = request.getHeader(HttpHeaders.AUTHORIZATION);
        if (authorization == null || !authorization.startsWith("Bearer ")) {
            filterChain.doFilter(request, response);
            return;
        }

        String rawToken = authorization.substring(7).trim();
        try {
            JwtTokenClaims claims = tokenService.parseAndValidate(rawToken, TokenType.ACCESS);
            UserAccount user = userAccountRepository.findByUsername(claims.username())
                    .orElseThrow(() -> new ApiException(HttpStatus.UNAUTHORIZED, "USER_NOT_FOUND", "Tài khoản không tồn tại."));

            if (!user.isEnabled()) {
                throw new ApiException(HttpStatus.UNAUTHORIZED, "USER_DISABLED", "Tài khoản đã bị vô hiệu hóa.");
            }
            if (user.getTokenVersion() != claims.tokenVersion()) {
                throw new ApiException(HttpStatus.UNAUTHORIZED, "TOKEN_REVOKED", "Token đã bị thu hồi.");
            }

            UserPrincipal principal = new UserPrincipal(user.getId(), user.getUsername(), user.getFullName(), user.getRole(), user.getTokenVersion());
            List<SimpleGrantedAuthority> authorities = List.of(new SimpleGrantedAuthority("ROLE_" + user.getRole().name()));
            Authentication authentication = new UsernamePasswordAuthenticationToken(principal, null, authorities);
            var context = SecurityContextHolder.createEmptyContext();
            context.setAuthentication(authentication);
            SecurityContextHolder.setContext(context);
            filterChain.doFilter(request, response);
        } catch (ApiException ex) {
            SecurityContextHolder.clearContext();
            authenticationEntryPoint.commence(request, response, new org.springframework.security.core.AuthenticationException(ex.getMessage(), ex) {
            });
        } finally {
            SecurityContextHolder.clearContext();
        }
    }

    @Override
    protected boolean shouldNotFilterErrorDispatch() {
        return true;
    }
}
