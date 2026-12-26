package com.brackethub.auth.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasItem;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.brackethub.IntegrationTest;
import com.brackethub.auth.service.AdminBootstrap;
import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.web.servlet.ResultActions;

class AdminUserControllerTest extends IntegrationTest {

    private static final String ADMIN_EMAIL = "admin@brackethub.test";
    private static final String ADMIN_PASSWORD = "test-admin-password";

    @Autowired
    private JdbcClient jdbcClient;

    @Autowired
    private JwtDecoder jwtDecoder;

    @Autowired
    private AdminBootstrap adminBootstrap;

    @Test
    void createsExactlyOneAdministratorAtStartup() throws Exception {
        adminBootstrap.run(null);

        assertThat(countAdmins()).isEqualTo(1);
        login(ADMIN_EMAIL, ADMIN_PASSWORD)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.user.role").value("ADMIN"));
    }

    @Test
    void requiresAuthentication() throws Exception {
        mockMvc.perform(get("/api/v1/admin/users"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void forbidsRegularUsers() throws Exception {
        String token = registerAndLogin(unique("alice"));

        mockMvc.perform(get("/api/v1/admin/users").header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.message").value("You do not have permission to perform this action"));
    }

    @Test
    void listsUsersForAdmin() throws Exception {
        String username = unique("bob");
        register(username, emailOf(username), PASSWORD);

        mockMvc.perform(get("/api/v1/admin/users").header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].username").value(hasItem(username)));
    }

    @Test
    void grantsOrganizerRoleThatAppearsInTheNextToken() throws Exception {
        String username = unique("carol");
        long userId = registerAndReturnId(username);

        changeRole(adminToken(), userId, "ORGANIZER")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.role").value("ORGANIZER"));

        String body = login(emailOf(username), PASSWORD).andReturn().getResponse().getContentAsString();
        String token = JsonPath.read(body, "$.accessToken");
        assertThat(jwtDecoder.decode(token).getClaimAsString("role")).isEqualTo("ORGANIZER");
    }

    @Test
    void rejectsAssigningTheAdminRole() throws Exception {
        long userId = registerAndReturnId(unique("dave"));

        changeRole(adminToken(), userId, "ADMIN")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("The ADMIN role cannot be assigned"));
    }

    @Test
    void rejectsChangingTheRoleOfAnAdministrator() throws Exception {
        String body = login(ADMIN_EMAIL, ADMIN_PASSWORD).andReturn().getResponse().getContentAsString();
        long adminId = ((Number) JsonPath.read(body, "$.user.id")).longValue();

        changeRole(adminToken(), adminId, "USER")
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("The role of an administrator cannot be changed"));
    }

    @Test
    void returnsNotFoundForUnknownUser() throws Exception {
        changeRole(adminToken(), Long.MAX_VALUE, "ORGANIZER")
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("User not found"));
    }

    @Test
    void rejectsUnknownRoleValue() throws Exception {
        long userId = registerAndReturnId(unique("erin"));

        changeRole(adminToken(), userId, "KING")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Malformed JSON request body"));
    }

    private String adminToken() throws Exception {
        String body = login(ADMIN_EMAIL, ADMIN_PASSWORD).andReturn().getResponse().getContentAsString();
        return JsonPath.read(body, "$.accessToken");
    }

    private long countAdmins() {
        return jdbcClient.sql("SELECT COUNT(*) FROM users WHERE role = 'ADMIN'")
                .query(Long.class)
                .single();
    }

    private ResultActions changeRole(String token, long userId, String role) throws Exception {
        return mockMvc.perform(put("/api/v1/admin/users/{userId}/role", userId)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"role": "%s"}
                        """.formatted(role)));
    }
}
