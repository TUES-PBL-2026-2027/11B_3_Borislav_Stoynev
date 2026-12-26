package com.brackethub.auth.dto.request;

import com.brackethub.auth.entity.Role;
import jakarta.validation.constraints.NotNull;

public record ChangeRoleRequest(
        @NotNull Role role
) {
}
