package com.codementor.service;

import com.codementor.config.AppProperties;
import com.codementor.dto.AuthResponse;
import com.codementor.dto.LoginRequest;
import com.codementor.dto.RegisterRequest;
import com.codementor.dto.UserResponse;
import com.codementor.entity.RefreshToken;
import com.codementor.entity.User;
import com.codementor.exception.ConflictException;
import com.codementor.exception.ResourceNotFoundException;
import com.codementor.exception.UnauthorizedException;
import com.codementor.repository.RefreshTokenRepository;
import com.codementor.repository.UserRepository;
import com.codementor.security.AuthenticatedUser;
import com.codementor.security.JwtService;
import com.codementor.util.TokenHashUtil;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;

@Service
public class AuthService {
    private static final Logger log = LoggerFactory.getLogger(AuthService.class);

    public record AuthSessionResult(AuthResponse authResponse, String rawRefreshToken) {
    }

    private final UserRepository userRepository;
    private final RefreshTokenRepository refreshTokenRepository;
    private final PasswordEncoder passwordEncoder;
    private final AuthenticationManager authenticationManager;
    private final JwtService jwtService;
    private final long refreshTokenExpirationMs;

    public AuthService(
            UserRepository userRepository,
            RefreshTokenRepository refreshTokenRepository,
            PasswordEncoder passwordEncoder,
            AuthenticationManager authenticationManager,
            JwtService jwtService,
            AppProperties properties
    ) {
        this.userRepository = userRepository;
        this.refreshTokenRepository = refreshTokenRepository;
        this.passwordEncoder = passwordEncoder;
        this.authenticationManager = authenticationManager;
        this.jwtService = jwtService;
        this.refreshTokenExpirationMs = properties.jwt().refreshTokenExpirationMs();
    }

    @Transactional
    public AuthSessionResult register(RegisterRequest request) {
        String username = request.username().trim();
        String email = request.email().trim().toLowerCase();

        if (userRepository.existsByUsernameIgnoreCase(username)) {
            throw new ConflictException("Username is already taken.");
        }
        if (userRepository.existsByEmailIgnoreCase(email)) {
            throw new ConflictException("An account with this email already exists.");
        }

        User user = new User(username, email, passwordEncoder.encode(request.password()));
        user = userRepository.save(user);

        return issueSession(user);
    }

    @Transactional
    public AuthSessionResult login(LoginRequest request) {
        Authentication authentication = authenticationManager.authenticate(
                new UsernamePasswordAuthenticationToken(request.identifier().trim(), request.password())
        );
        AuthenticatedUser principal = (AuthenticatedUser) authentication.getPrincipal();
        User user = userRepository.findById(principal.getId())
                .orElseThrow(() -> new UnauthorizedException("Invalid credentials."));
        return issueSession(user);
    }

    @Transactional(noRollbackFor = UnauthorizedException.class)
    public AuthSessionResult refresh(String rawRefreshToken) {
        if (rawRefreshToken == null || rawRefreshToken.isBlank()) {
            throw new UnauthorizedException("Session expired. Please sign in again.");
        }

        String tokenHash = TokenHashUtil.sha256Hex(rawRefreshToken);
        RefreshToken existing = refreshTokenRepository.findByTokenHash(tokenHash)
                .orElseThrow(() -> new UnauthorizedException("Invalid session. Please sign in again."));

        if (existing.isRevoked()) {
            // Possible refresh token replay — revoke all active sessions for this user.
            log.warn("Detected reuse of revoked refresh token for userId={}; revoking all active tokens",
                    existing.getUser().getId());
            refreshTokenRepository.revokeAllActiveByUserId(existing.getUser().getId());
            throw new UnauthorizedException("Session invalidated for security. Please sign in again.");
        }

        Instant now = Instant.now();
        if (existing.isExpired(now)) {
            existing.setRevoked(true);
            refreshTokenRepository.save(existing);
            throw new UnauthorizedException("Session expired. Please sign in again.");
        }

        // Rotate: revoke old refresh token and issue a new pair.
        existing.setRevoked(true);
        refreshTokenRepository.save(existing);
        return issueSession(existing.getUser());
    }

    @Transactional
    public void logout(String rawRefreshToken) {
        if (rawRefreshToken == null || rawRefreshToken.isBlank()) {
            return;
        }
        String tokenHash = TokenHashUtil.sha256Hex(rawRefreshToken);
        refreshTokenRepository.findByTokenHash(tokenHash).ifPresent(token -> {
            token.setRevoked(true);
            refreshTokenRepository.save(token);
        });
    }

    @Transactional(readOnly = true)
    public UserResponse getCurrentUser(Long userId) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found."));
        return UserResponse.from(user);
    }

    private AuthSessionResult issueSession(User user) {
        AuthenticatedUser principal = AuthenticatedUser.from(user);
        String accessToken = jwtService.generateAccessToken(principal);

        String rawRefreshToken = TokenHashUtil.generateOpaqueToken();
        String tokenHash = TokenHashUtil.sha256Hex(rawRefreshToken);
        Instant expiresAt = Instant.now().plusMillis(refreshTokenExpirationMs);
        refreshTokenRepository.save(new RefreshToken(user, tokenHash, expiresAt));

        AuthResponse response = new AuthResponse(
                accessToken,
                jwtService.getAccessTokenExpirationMs(),
                UserResponse.from(user)
        );
        return new AuthSessionResult(response, rawRefreshToken);
    }
}
