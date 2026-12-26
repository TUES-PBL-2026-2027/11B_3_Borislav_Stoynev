package com.brackethub.auth.controller;

import com.brackethub.auth.dto.request.LoginRequest;
import com.brackethub.auth.dto.request.RegisterRequest;
import com.brackethub.auth.dto.response.AuthResponse;
import com.brackethub.auth.dto.response.CsrfResponse;
import com.brackethub.auth.dto.response.UserResponse;
import com.brackethub.auth.entity.User;
import com.brackethub.auth.service.AccountService;
import com.brackethub.auth.service.AuthService;
import com.brackethub.auth.service.AuthSession;
import com.brackethub.exception.custom.InvalidRefreshTokenException;
import jakarta.validation.Valid;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.web.bind.annotation.CookieValue;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/auth")
public class AuthController {

    private final AccountService accountService;
    private final AuthService authService;
    private final RefreshTokenCookies refreshTokenCookies;

    public AuthController(AccountService accountService,
                          AuthService authService,
                          RefreshTokenCookies refreshTokenCookies) {
        this.accountService = accountService;
        this.authService = authService;
        this.refreshTokenCookies = refreshTokenCookies;
    }

    @GetMapping("/csrf")
    public ResponseEntity<CsrfResponse> csrf(CsrfToken csrfToken) {
        CsrfResponse response = new CsrfResponse(csrfToken.getHeaderName(), csrfToken.getToken());
        return ResponseEntity.status(HttpStatus.OK).body(response);
    }

    @PostMapping("/register")
    public ResponseEntity<UserResponse> register(@Valid @RequestBody RegisterRequest request) {
        User user = accountService.register(request.username(), request.email(), request.password());
        return ResponseEntity.status(HttpStatus.CREATED).body(UserResponse.from(user));
    }

    @PostMapping("/login")
    public ResponseEntity<AuthResponse> login(@Valid @RequestBody LoginRequest request) {
        AuthSession session = authService.login(request.email(), request.password());
        return withRefreshCookie(session);
    }

    @PostMapping("/refresh")
    public ResponseEntity<AuthResponse> refresh(
            @CookieValue(name = RefreshTokenCookies.NAME, required = false) String refreshToken) {
        if (refreshToken == null || refreshToken.isBlank()) {
            throw new InvalidRefreshTokenException("Refresh token is missing");
        }
        AuthSession session = authService.refresh(refreshToken);
        return withRefreshCookie(session);
    }

    @PostMapping("/logout")
    public ResponseEntity<Void> logout(
            @CookieValue(name = RefreshTokenCookies.NAME, required = false) String refreshToken) {
        if (refreshToken != null && !refreshToken.isBlank()) {
            authService.logout(refreshToken);
        }
        return ResponseEntity.status(HttpStatus.NO_CONTENT)
                .header(HttpHeaders.SET_COOKIE, refreshTokenCookies.clear())
                .build();
    }

    private ResponseEntity<AuthResponse> withRefreshCookie(AuthSession session) {
        return ResponseEntity.status(HttpStatus.OK)
                .header(HttpHeaders.SET_COOKIE, refreshTokenCookies.create(session.refreshToken()))
                .body(AuthResponse.from(session));
    }
}