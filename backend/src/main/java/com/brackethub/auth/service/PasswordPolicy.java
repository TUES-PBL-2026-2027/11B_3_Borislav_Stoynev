package com.brackethub.auth.service;

import com.brackethub.exception.custom.InvalidRequestException;
import java.nio.charset.StandardCharsets;
import org.springframework.stereotype.Component;

@Component
public class PasswordPolicy {

    private static final int MIN_LENGTH = 10;
    private static final int MAX_BYTES = 72;

    public void validate(String password) {
        if (password == null || password.isBlank()) {
            throw new InvalidRequestException("Password is required");
        }
        if (password.length() < MIN_LENGTH) {
            throw new InvalidRequestException("Password must be at least " + MIN_LENGTH + " characters long");
        }
        if (password.getBytes(StandardCharsets.UTF_8).length > MAX_BYTES) {
            throw new InvalidRequestException("Password must be at most " + MAX_BYTES + " bytes long");
        }
    }
}