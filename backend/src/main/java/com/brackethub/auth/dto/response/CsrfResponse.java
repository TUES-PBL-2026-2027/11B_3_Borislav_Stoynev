package com.brackethub.auth.dto.response;

public record CsrfResponse(
        String headerName,
        String token
) {
}