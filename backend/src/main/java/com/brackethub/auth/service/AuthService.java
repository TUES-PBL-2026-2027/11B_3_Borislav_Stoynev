package com.brackethub.auth.service;

import com.brackethub.auth.entity.User;
import com.brackethub.auth.repository.UserRepository;
import com.brackethub.exception.custom.InvalidCredentialsException;
import com.brackethub.exception.custom.InvalidRefreshTokenException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AuthService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final AccessTokenService accessTokenService;
    private final RefreshTokenService refreshTokenService;

    public AuthService(UserRepository userRepository,
                       PasswordEncoder passwordEncoder,
                       AccessTokenService accessTokenService,
                       RefreshTokenService refreshTokenService) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.accessTokenService = accessTokenService;
        this.refreshTokenService = refreshTokenService;
    }

    @Transactional
    public AuthSession login(String email, String password) {
        User user = userRepository.findByEmail(email)
                .filter(found -> passwordEncoder.matches(password, found.passwordHash()))
                .orElseThrow(() -> new InvalidCredentialsException("Invalid email or password"));
        return startSession(user);
    }

    @Transactional
    public AuthSession refresh(String refreshToken) {
        long userId = refreshTokenService.consume(refreshToken);
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new InvalidRefreshTokenException("Refresh token is invalid or expired"));
        return startSession(user);
    }

    @Transactional
    public void logout(String refreshToken) {
        refreshTokenService.revoke(refreshToken);
    }

    private AuthSession startSession(User user) {
        AccessToken accessToken = accessTokenService.issue(user);
        String refreshToken = refreshTokenService.createSession(user.id());
        return new AuthSession(user, accessToken, refreshToken);
    }
}