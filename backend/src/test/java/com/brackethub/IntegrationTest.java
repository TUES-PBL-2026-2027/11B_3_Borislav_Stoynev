package com.brackethub;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

import com.jayway.jsonpath.JsonPath;
import jakarta.servlet.http.Cookie;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import(TestcontainersConfiguration.class)
public abstract class IntegrationTest {

    protected static final String PASSWORD = "correct-horse-battery";
    protected static final String CSRF_TOKEN = "test-csrf-token";
    protected static final String CSRF_HEADER = "X-XSRF-TOKEN";
    protected static final String ADMIN_EMAIL = "admin@brackethub.test";
    protected static final String ADMIN_PASSWORD = "test-admin-password";

    @Autowired
    protected MockMvc mockMvc;

    protected static String unique(String prefix) {
        return prefix + "_" + UUID.randomUUID().toString().substring(0, 8);
    }

    protected static String emailOf(String username) {
        return username + "@example.com";
    }

    protected static Cookie csrfCookie() {
        return new Cookie("XSRF-TOKEN", CSRF_TOKEN);
    }

    protected ResultActions register(String username, String email, String password) throws Exception {
        return mockMvc.perform(post("/api/v1/auth/register")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"username": "%s", "email": "%s", "password": "%s"}
                        """.formatted(username, email, password)));
    }

    protected ResultActions login(String email, String password) throws Exception {
        return mockMvc.perform(post("/api/v1/auth/login")
                .cookie(csrfCookie())
                .header(CSRF_HEADER, CSRF_TOKEN)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"email": "%s", "password": "%s"}
                        """.formatted(email, password)));
    }

    protected long registerAndReturnId(String username) throws Exception {
        String body = register(username, emailOf(username), PASSWORD).andReturn().getResponse().getContentAsString();
        return ((Number) JsonPath.read(body, "$.id")).longValue();
    }

    protected String registerAndLogin(String username) throws Exception {
        register(username, emailOf(username), PASSWORD);
        return accessToken(emailOf(username), PASSWORD);
    }

    protected String accessToken(String email, String password) throws Exception {
        String body = login(email, password).andReturn().getResponse().getContentAsString();
        return JsonPath.read(body, "$.accessToken");
    }

    protected String adminToken() throws Exception {
        return accessToken(ADMIN_EMAIL, ADMIN_PASSWORD);
    }
}