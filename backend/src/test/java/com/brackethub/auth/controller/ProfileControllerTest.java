package com.brackethub.auth.controller;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.cookie;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.brackethub.IntegrationTest;
import com.jayway.jsonpath.JsonPath;
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.ResultActions;

class ProfileControllerTest extends IntegrationTest {

    @Test
    void requiresAuthentication() throws Exception {
        mockMvc.perform(get("/api/v1/users/me"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.message").value("Authentication required"));
    }

    @Test
    void returnsTheCurrentUser() throws Exception {
        String username = unique("alice");
        String token = registerAndLogin(username);

        mockMvc.perform(get("/api/v1/users/me").header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.username").value(username))
                .andExpect(jsonPath("$.role").value("USER"));
    }

    @Test
    void changesUsername() throws Exception {
        String token = registerAndLogin(unique("bob"));
        String newUsername = unique("robert");

        changeUsername(token, "  " + newUsername + "  ")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.username").value(newUsername));
        mockMvc.perform(get("/api/v1/users/me").header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(jsonPath("$.username").value(newUsername));
    }

    @Test
    void allowsChangingTheCaseOfOwnUsername() throws Exception {
        String username = unique("carol");
        String token = registerAndLogin(username);

        changeUsername(token, username.toUpperCase())
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.username").value(username.toUpperCase()));
    }

    @Test
    void rejectsUsernameTakenByAnotherUser() throws Exception {
        String takenUsername = unique("dave");
        register(takenUsername, emailOf(takenUsername), PASSWORD);
        String token = registerAndLogin(unique("erin"));

        changeUsername(token, takenUsername.toUpperCase())
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("Username is already taken"));
    }

    @Test
    void rejectsTooShortUsername() throws Exception {
        String token = registerAndLogin(unique("frank"));

        changeUsername(token, "ab")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors.username").exists());
    }

    @Test
    void rejectsWrongCurrentPassword() throws Exception {
        String token = registerAndLogin(unique("grace"));

        changePassword(token, "wrong-password-123", "new-password-456")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Current password is incorrect"));
    }

    @Test
    void rejectsWeakNewPassword() throws Exception {
        String token = registerAndLogin(unique("henry"));

        changePassword(token, PASSWORD, "short")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Password must be at least 10 characters long"));
    }

    @Test
    void changesPasswordAndRevokesAllSessions() throws Exception {
        String username = unique("irene");
        register(username, emailOf(username), PASSWORD);
        MvcResult loginResult = login(emailOf(username), PASSWORD).andReturn();
        String token = JsonPath.read(loginResult.getResponse().getContentAsString(), "$.accessToken");
        Cookie refreshCookie = loginResult.getResponse().getCookie(RefreshTokenCookies.NAME);

        changePassword(token, PASSWORD, "new-password-456")
                .andExpect(status().isNoContent())
                .andExpect(cookie().maxAge(RefreshTokenCookies.NAME, 0));

        mockMvc.perform(post("/api/v1/auth/refresh")
                        .cookie(csrfCookie(), refreshCookie)
                        .header(CSRF_HEADER, CSRF_TOKEN))
                .andExpect(status().isUnauthorized());
        login(emailOf(username), PASSWORD).andExpect(status().isUnauthorized());
        login(emailOf(username), "new-password-456").andExpect(status().isOk());
    }

    private ResultActions changeUsername(String token, String username) throws Exception {
        return mockMvc.perform(put("/api/v1/users/me/username")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"username": "%s"}
                        """.formatted(username)));
    }

    private ResultActions changePassword(String token, String currentPassword, String newPassword) throws Exception {
        return mockMvc.perform(put("/api/v1/users/me/password")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"currentPassword": "%s", "newPassword": "%s"}
                        """.formatted(currentPassword, newPassword)));
    }
}
