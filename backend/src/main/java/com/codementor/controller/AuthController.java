package com.codementor.controller;

import com.codementor.dto.AuthResponse;
import com.codementor.dto.LoginRequest;
import com.codementor.dto.RegisterRequest;
import com.codementor.dto.UserResponse;
import com.codementor.security.AuthenticatedUser;
import com.codementor.security.CookieService;
import com.codementor.service.AuthService;
import com.codementor.service.RateLimitService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseCookie;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/auth")
public class AuthController {
    private final AuthService authService;
    private final CookieService cookieService;
    private final RateLimitService rateLimitService;

    public AuthController(
            AuthService authService,
            CookieService cookieService,
            RateLimitService rateLimitService
    ) {
        this.authService = authService;
        this.cookieService = cookieService;
        this.rateLimitService = rateLimitService;
    }

    @PostMapping("/register")
    public ResponseEntity<AuthResponse> register(
            @Valid @RequestBody RegisterRequest request,
            HttpServletRequest servletRequest
    ) {
        rateLimitService.checkAuthLimit(clientKey(servletRequest));
        AuthService.AuthSessionResult result = authService.register(request);
        ResponseCookie cookie = cookieService.buildRefreshTokenCookie(result.rawRefreshToken());
        return ResponseEntity.status(HttpStatus.CREATED)
                .header(HttpHeaders.SET_COOKIE, cookie.toString())
                .body(result.authResponse());
    }

    @PostMapping("/login")
    public ResponseEntity<AuthResponse> login(
            @Valid @RequestBody LoginRequest request,
            HttpServletRequest servletRequest
    ) {
        rateLimitService.checkAuthLimit(clientKey(servletRequest));
        AuthService.AuthSessionResult result = authService.login(request);
        ResponseCookie cookie = cookieService.buildRefreshTokenCookie(result.rawRefreshToken());
        return ResponseEntity.ok()
                .header(HttpHeaders.SET_COOKIE, cookie.toString())
                .body(result.authResponse());
    }

    @PostMapping("/refresh")
    public ResponseEntity<AuthResponse> refresh(HttpServletRequest servletRequest) {
        rateLimitService.checkAuthLimit(clientKey(servletRequest));
        String rawRefreshToken = cookieService.extractRefreshToken(servletRequest).orElse(null);
        AuthService.AuthSessionResult result = authService.refresh(rawRefreshToken);
        ResponseCookie cookie = cookieService.buildRefreshTokenCookie(result.rawRefreshToken());
        return ResponseEntity.ok()
                .header(HttpHeaders.SET_COOKIE, cookie.toString())
                .body(result.authResponse());
    }

    @PostMapping("/logout")
    public ResponseEntity<Void> logout(HttpServletRequest servletRequest) {
        String rawRefreshToken = cookieService.extractRefreshToken(servletRequest).orElse(null);
        authService.logout(rawRefreshToken);
        ResponseCookie cleared = cookieService.clearRefreshTokenCookie();
        return ResponseEntity.noContent()
                .header(HttpHeaders.SET_COOKIE, cleared.toString())
                .build();
    }

    @GetMapping("/me")
    public ResponseEntity<UserResponse> me(@AuthenticationPrincipal AuthenticatedUser principal) {
        return ResponseEntity.ok(authService.getCurrentUser(principal.getId()));
    }

    private String clientKey(HttpServletRequest request) {
        String remoteAddr = request.getRemoteAddr();
        return (remoteAddr == null || remoteAddr.isBlank()) ? "unknown" : remoteAddr;
    }
}
