package com.brackethub.auth.service;

import com.brackethub.auth.entity.Role;
import com.brackethub.auth.entity.User;
import com.brackethub.auth.repository.UserRepository;
import com.brackethub.exception.custom.DuplicateResourceException;
import com.brackethub.exception.custom.ResourceNotFoundException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AccountService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final PasswordPolicy passwordPolicy;

    public AccountService(UserRepository userRepository,
                          PasswordEncoder passwordEncoder,
                          PasswordPolicy passwordPolicy) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.passwordPolicy = passwordPolicy;
    }

    @Transactional
    public User register(String username, String email, String password) {
        return createAccount(username, email, password, Role.USER);
    }

    @Transactional
    public User createAccount(String username, String email, String password, Role role) {
        passwordPolicy.validate(password);
        if (userRepository.existsByUsername(username)) {
            throw new DuplicateResourceException("Username is already taken");
        }
        if (userRepository.existsByEmail(email)) {
            throw new DuplicateResourceException("Email is already registered");
        }
        long userId = userRepository.insert(username, email, passwordEncoder.encode(password), role);
        return getUser(userId);
    }

    @Transactional(readOnly = true)
    public User getUser(long userId) {
        return userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));
    }
}