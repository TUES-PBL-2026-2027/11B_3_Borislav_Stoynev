package com.brackethub.auth.controller;

import com.brackethub.auth.dto.request.ChangePasswordRequest;
import com.brackethub.auth.dto.request.ChangeUsernameRequest;
import com.brackethub.auth.dto.response.UserResponse;
import com.brackethub.auth.entity.User;
import com.brackethub.auth.service.AccountService;
import com.brackethub.security.CurrentUser;
import jakarta.validation.Valid;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/users/me")
public class ProfileController {

    private final AccountService accountService;
    private final RefreshTokenCookies refreshTokenCookies;

    public ProfileController(AccountService accountService, RefreshTokenCookies refreshTokenCookies) {
        this.accountService = accountService;
        this.refreshTokenCookies = refreshTokenCookies;
    }

    @GetMapping
    public ResponseEntity<UserResponse> getProfile(@CurrentUser Long userId) {
        User user = accountService.getUser(userId);
        return ResponseEntity.status(HttpStatus.OK).body(UserResponse.from(user));
    }

    @PutMapping("/username")
    public ResponseEntity<UserResponse> changeUsername(@CurrentUser Long userId,
                                                       @Valid @RequestBody ChangeUsernameRequest request) {
        User user = accountService.changeUsername(userId, request.username());
        return ResponseEntity.status(HttpStatus.OK).body(UserResponse.from(user));
    }

    @PutMapping("/password")
    public ResponseEntity<Void> changePassword(@CurrentUser Long userId,
                                               @Valid @RequestBody ChangePasswordRequest request) {
        accountService.changePassword(userId, request.currentPassword(), request.newPassword());
        return ResponseEntity.status(HttpStatus.NO_CONTENT)
                .header(HttpHeaders.SET_COOKIE, refreshTokenCookies.clear())
                .build();
    }
}
