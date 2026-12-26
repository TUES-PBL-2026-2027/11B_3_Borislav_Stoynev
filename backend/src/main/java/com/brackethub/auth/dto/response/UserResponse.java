package com.brackethub.auth.dto.response;

import com.brackethub.auth.entity.Role;
import com.brackethub.auth.entity.User;
import java.time.OffsetDateTime;

public record UserResponse(
        long id,
        String username,
        String email,
        Role role,
        OffsetDateTime createdAt
) {

    public static UserResponse from(User user) {
        return new UserResponse(user.id(), user.username(), user.email(), user.role(), user.createdAt());
    }
}