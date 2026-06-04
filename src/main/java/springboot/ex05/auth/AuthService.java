package springboot.ex05.auth;

import java.time.Clock;
import java.time.Instant;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import springboot.ex05.auth.dto.AuthResponse;
import springboot.ex05.auth.dto.LoginRequest;
import springboot.ex05.auth.dto.RefreshRequest;
import springboot.ex05.auth.dto.RevokeResponse;
import springboot.ex05.config.JwtProperties;
import springboot.ex05.error.ApiException;
import springboot.ex05.refresh.RefreshToken;
import springboot.ex05.refresh.RefreshTokenRepository;
import springboot.ex05.refresh.RefreshTokenStatus;
import springboot.ex05.security.UserPrincipal;
import springboot.ex05.token.IssuedToken;
import springboot.ex05.token.JwtTokenClaims;
import springboot.ex05.token.JwtTokenService;
import springboot.ex05.token.TokenType;
import springboot.ex05.user.UserAccount;
import springboot.ex05.user.UserAccountRepository;
import springboot.ex05.user.UserAccountService;

@Service
public class AuthService {

    private final UserAccountService userAccountService;
    private final UserAccountRepository userAccountRepository;
    private final RefreshTokenRepository refreshTokenRepository;
    private final JwtTokenService jwtTokenService;
    private final JwtProperties jwtProperties;
    private final Clock clock;

    public AuthService(
            UserAccountService userAccountService,
            UserAccountRepository userAccountRepository,
            RefreshTokenRepository refreshTokenRepository,
            JwtTokenService jwtTokenService,
            JwtProperties jwtProperties,
            Clock clock) {
        this.userAccountService = userAccountService;
        this.userAccountRepository = userAccountRepository;
        this.refreshTokenRepository = refreshTokenRepository;
        this.jwtTokenService = jwtTokenService;
        this.jwtProperties = jwtProperties;
        this.clock = clock;
    }

    @Transactional
    public AuthResponse login(LoginRequest request) {
        UserAccount user = userAccountService.requireByUsername(request.username());
        userAccountService.verifyPassword(user, request.password());
        return issueTokenPair(user);
    }

    @Transactional
    public AuthResponse refresh(RefreshRequest request) {
        JwtTokenClaims claims = jwtTokenService.parseAndValidate(request.refreshToken(), TokenType.REFRESH);
        RefreshToken storedToken = refreshTokenRepository.findByJti(claims.jti())
                .orElseThrow(() -> new ApiException(HttpStatus.UNAUTHORIZED, "REFRESH_TOKEN_UNKNOWN", "Refresh token không hợp lệ."));

        if (!jwtTokenService.hashToken(request.refreshToken()).equals(storedToken.getTokenHash())) {
            throw new ApiException(HttpStatus.UNAUTHORIZED, "REFRESH_TOKEN_TAMPERED", "Refresh token không hợp lệ.");
        }
        if (storedToken.getStatus() != RefreshTokenStatus.ACTIVE) {
            throw new ApiException(HttpStatus.UNAUTHORIZED, "REFRESH_TOKEN_REVOKED", "Refresh token đã bị thu hồi.");
        }

        UserAccount user = storedToken.getUser();
        if (!user.isEnabled()) {
            throw new ApiException(HttpStatus.UNAUTHORIZED, "USER_DISABLED", "Tài khoản đã bị vô hiệu hóa.");
        }
        if (user.getTokenVersion() != claims.tokenVersion()) {
            throw new ApiException(HttpStatus.UNAUTHORIZED, "TOKEN_REVOKED", "Token đã bị thu hồi.");
        }

        storedToken.setStatus(RefreshTokenStatus.USED);
        storedToken.setUsedAt(clock.instant());
        refreshTokenRepository.save(storedToken);
        return issueTokenPair(user);
    }

    @Transactional
    public RevokeResponse revokeCurrent(Authentication authentication) {
        UserPrincipal principal = (UserPrincipal) authentication.getPrincipal();
        UserAccount user = userAccountService.requireByUsername(principal.username());
        return revokeUser(user);
    }

    @Transactional
    public RevokeResponse revokeUserByUsername(String username) {
        UserAccount user = userAccountService.requireByUsername(username);
        return revokeUser(user);
    }

    private RevokeResponse revokeUser(UserAccount user) {
        user.incrementTokenVersion();
        userAccountRepository.save(user);
        List<RefreshToken> activeTokens = refreshTokenRepository.findAllByUser_UsernameAndStatus(user.getUsername(), RefreshTokenStatus.ACTIVE);
        Instant now = clock.instant();
        for (RefreshToken token : activeTokens) {
            token.setStatus(RefreshTokenStatus.REVOKED);
            token.setRevokedAt(now);
        }
        refreshTokenRepository.saveAll(activeTokens);
        return new RevokeResponse(user.getUsername(), user.getTokenVersion(), "Đã thu hồi toàn bộ phiên đăng nhập.");
    }

    private AuthResponse issueTokenPair(UserAccount user) {
        Instant now = clock.instant();
        IssuedToken accessToken = jwtTokenService.issueToken(user, TokenType.ACCESS, now, jwtProperties.accessTokenExpiration());
        IssuedToken refreshToken = jwtTokenService.issueToken(user, TokenType.REFRESH, now, jwtProperties.refreshTokenExpiration());

        RefreshToken persistedRefreshToken = new RefreshToken();
        persistedRefreshToken.setJti(refreshToken.claims().jti());
        persistedRefreshToken.setTokenHash(jwtTokenService.hashToken(refreshToken.token()));
        persistedRefreshToken.setStatus(RefreshTokenStatus.ACTIVE);
        persistedRefreshToken.setExpiresAt(refreshToken.claims().expiresAt());
        persistedRefreshToken.setUser(user);
        refreshTokenRepository.save(persistedRefreshToken);

        return new AuthResponse(
                "Bearer",
                accessToken.token(),
                jwtProperties.accessTokenExpiration().toSeconds(),
                refreshToken.token(),
                jwtProperties.refreshTokenExpiration().toSeconds(),
                user.getUsername(),
                user.getRole().name());
    }
}
