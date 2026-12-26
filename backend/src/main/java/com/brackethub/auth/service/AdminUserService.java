package com.brackethub.auth.service;

import com.brackethub.auth.entity.Role;
import com.brackethub.auth.entity.User;
import com.brackethub.auth.repository.UserRepository;
import com.brackethub.exception.custom.InvalidRequestException;
import com.brackethub.exception.custom.InvalidStateException;
import com.brackethub.exception.custom.ResourceNotFoundException;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AdminUserService {

    private final UserRepository userRepository;

    public AdminUserService(UserRepository userRepository) {
        this.userRepository = userRepository;
    }

    @Transactional(readOnly = true)
    public List<User> listUsers() {
        return userRepository.findAll();
    }

    @Transactional
    public User changeRole(long userId, Role role) {
        if (role == Role.ADMIN) {
            throw new InvalidRequestException("The ADMIN role cannot be assigned");
        }
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));
        if (user.role() == Role.ADMIN) {
            throw new InvalidStateException("The role of an administrator cannot be changed");
        }
        userRepository.updateRole(userId, role);
        return userRepository.findById(userId).orElseThrow();
    }
}
