package com.brackethub.auth.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.cookie;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.brackethub.IntegrationTest;
import com.jayway.jsonpath.JsonPath;
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.ResultActions;

class AuthControllerTest extends IntegrationTest {

    @Autowired
    private JwtDecoder jwtDecoder;

    @Test
    void registersUser() throws Exception {
        String username = unique("alice");

        register(username, emailOf(username), PASSWORD)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").isNumber())
                .andExpect(jsonPath("$.username").value(username))
                .andExpect(jsonPath("$.email").value(emailOf(username)))
                .andExpect(jsonPath("$.role").value("USER"))
                .andExpect(jsonPath("$.passwordHash").doesNotExist())
                .andExpect(jsonPath("$.password").doesNotExist());
    }

    @Test
    void trimsUsernameAndEmailOnRegistration() throws Exception {
        String username = unique("bob");

        register("  " + username + "  ", "  " + emailOf(username) + "  ", PASSWORD)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.username").value(username))
                .andExpect(jsonPath("$.email").value(emailOf(username)));
    }

    @Test
    void rejectsDuplicateUsernameIgnoringCase() throws Exception {
        String username = unique("carol");
        register(username, emailOf(username), PASSWORD);

        register(username.toUpperCase(), emailOf(unique("other")), PASSWORD)
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("Username is already taken"));
    }

    @Test
    void rejectsDuplicateEmailIgnoringCase() throws Exception {
        String username = unique("dave");
        register(username, emailOf(username), PASSWORD);

        register(unique("other"), emailOf(username).toUpperCase(), PASSWORD)
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("Email is already registered"));
    }

    @Test
    void rejectsInvalidRegistrationFields() throws Exception {
        register("ab", "not-an-email", PASSWORD)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Validation failed"))
                .andExpect(jsonPath("$.fieldErrors.username").exists())
                .andExpect(jsonPath("$.fieldErrors.email").exists());
    }

    @Test
    void rejectsShortPassword() throws Exception {
        String username = unique("erin");

        register(username, emailOf(username), "short")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Password must be at least 10 characters long"));
    }

    @Test
    void returnsCsrfToken() throws Exception {
        mockMvc.perform(get("/api/v1/auth/csrf"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.headerName").value(CSRF_HEADER))
                .andExpect(jsonPath("$.token").isNotEmpty())
                .andExpect(cookie().exists("XSRF-TOKEN"));
    }

    @Test
    void logsInAndSetsRefreshCookie() throws Exception {
        String username = unique("frank");
        long userId = registerAndReturnId(username);

        MvcResult result = login(emailOf(username).toUpperCase(), PASSWORD)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.tokenType").value("Bearer"))
                .andExpect(jsonPath("$.expiresIn").value(900))
                .andExpect(jsonPath("$.user.username").value(username))
                .andExpect(cookie().httpOnly(RefreshTokenCookies.NAME, true))
                .andExpect(cookie().path(RefreshTokenCookies.NAME, "/api/v1/auth"))
                .andExpect(header().string("Set-Cookie", containsString("SameSite=Strict")))
                .andReturn();

        Jwt jwt = jwtDecoder.decode(JsonPath.read(result.getResponse().getContentAsString(), "$.accessToken"));
        assertThat(jwt.getSubject()).isEqualTo(String.valueOf(userId));
        assertThat(jwt.getClaimAsString("role")).isEqualTo("USER");
    }

    @Test
    void rejectsWrongPasswordAndUnknownEmailWithSameMessage() throws Exception {
        String username = unique("grace");
        register(username, emailOf(username), PASSWORD);

        login(emailOf(username), "wrong-password-123")
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.message").value("Invalid email or password"));
        login(emailOf(unique("nobody")), PASSWORD)
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.message").value("Invalid email or password"));
    }

    @Test
    void rejectsLoginWithoutCsrfToken() throws Exception {
        mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.message").value("Invalid or missing CSRF token"));
    }

    @Test
    void refreshRotatesTheRefreshToken() throws Exception {
        String username = unique("henry");
        register(username, emailOf(username), PASSWORD);
        Cookie firstCookie = login(emailOf(username), PASSWORD).andReturn().getResponse()
                .getCookie(RefreshTokenCookies.NAME);

        MvcResult refreshed = refresh(firstCookie)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.accessToken").isNotEmpty())
                .andExpect(jsonPath("$.user.username").value(username))
                .andReturn();
        Cookie secondCookie = refreshed.getResponse().getCookie(RefreshTokenCookies.NAME);

        assertThat(secondCookie.getValue()).isNotEqualTo(firstCookie.getValue());
        refresh(firstCookie)
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.message").value("Refresh token is invalid or expired"));
        refresh(secondCookie).andExpect(status().isOk());
    }

    @Test
    void rejectsRefreshWithoutCookie() throws Exception {
        mockMvc.perform(post("/api/v1/auth/refresh")
                        .cookie(csrfCookie())
                        .header(CSRF_HEADER, CSRF_TOKEN))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.message").value("Refresh token is missing"));
    }

    @Test
    void logoutRevokesTheRefreshToken() throws Exception {
        String username = unique("irene");
        register(username, emailOf(username), PASSWORD);
        Cookie refreshCookie = login(emailOf(username), PASSWORD).andReturn().getResponse()
                .getCookie(RefreshTokenCookies.NAME);

        mockMvc.perform(post("/api/v1/auth/logout")
                        .cookie(csrfCookie(), refreshCookie)
                        .header(CSRF_HEADER, CSRF_TOKEN))
                .andExpect(status().isNoContent())
                .andExpect(cookie().maxAge(RefreshTokenCookies.NAME, 0));

        refresh(refreshCookie).andExpect(status().isUnauthorized());
    }

    @Test
    void logoutWithoutCookieSucceeds() throws Exception {
        mockMvc.perform(post("/api/v1/auth/logout")
                        .cookie(csrfCookie())
                        .header(CSRF_HEADER, CSRF_TOKEN))
                .andExpect(status().isNoContent());
    }

    private ResultActions refresh(Cookie refreshCookie) throws Exception {
        return mockMvc.perform(post("/api/v1/auth/refresh")
                .cookie(csrfCookie(), refreshCookie)
                .header(CSRF_HEADER, CSRF_TOKEN));
    }
}