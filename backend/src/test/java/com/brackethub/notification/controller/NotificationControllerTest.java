package com.brackethub.notification.controller;

import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.brackethub.IntegrationTest;
import com.brackethub.notification.entity.NotificationType;
import com.brackethub.notification.service.NotificationService;
import com.jayway.jsonpath.JsonPath;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.test.web.servlet.ResultActions;

class NotificationControllerTest extends IntegrationTest {

    @Autowired
    private NotificationService notificationService;

    @Test
    void requiresAuthentication() throws Exception {
        mockMvc.perform(get("/api/v1/notifications"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void returnsOnlyOwnNotificationsNewestFirst() throws Exception {
        String alice = unique("alice");
        long aliceId = registerAndReturnId(alice);
        long bobId = registerAndReturnId(unique("bob"));
        notifyUser(aliceId, "First");
        notifyUser(aliceId, "Second");
        notifyUser(bobId, "Not for Alice");

        getInbox(accessToken(emailOf(alice), PASSWORD))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(2)))
                .andExpect(jsonPath("$[0].message").value("Second"))
                .andExpect(jsonPath("$[0].type").value("TEAM_INVITATION"))
                .andExpect(jsonPath("$[0].targetPath").value("/invitations"))
                .andExpect(jsonPath("$[0].readAt").value(nullValue()))
                .andExpect(jsonPath("$[1].message").value("First"));
    }

    @Test
    void marksNotificationAsReadAndUpdatesUnreadCount() throws Exception {
        String carol = unique("carol");
        long carolId = registerAndReturnId(carol);
        notifyUser(carolId, "First");
        notifyUser(carolId, "Second");
        String token = accessToken(emailOf(carol), PASSWORD);
        long notificationId = firstNotificationId(token);

        countUnread(token).andExpect(jsonPath("$.count").value(2));
        markRead(token, notificationId).andExpect(status().isNoContent());
        markRead(token, notificationId).andExpect(status().isNoContent());

        countUnread(token).andExpect(jsonPath("$.count").value(1));
        getInbox(token).andExpect(jsonPath("$[0].readAt").isNotEmpty());
    }

    @Test
    void deletesNotification() throws Exception {
        String dave = unique("dave");
        notifyUser(registerAndReturnId(dave), "Hello");
        String token = accessToken(emailOf(dave), PASSWORD);

        deleteNotification(token, firstNotificationId(token)).andExpect(status().isNoContent());

        getInbox(token).andExpect(jsonPath("$", hasSize(0)));
    }

    @Test
    void hidesNotificationsOfOtherUsers() throws Exception {
        String erin = unique("erin");
        notifyUser(registerAndReturnId(erin), "Private");
        String erinToken = accessToken(emailOf(erin), PASSWORD);
        long notificationId = firstNotificationId(erinToken);
        String otherToken = registerAndLogin(unique("frank"));

        markRead(otherToken, notificationId)
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("Notification not found"));
        deleteNotification(otherToken, notificationId).andExpect(status().isNotFound());

        countUnread(erinToken).andExpect(jsonPath("$.count").value(1));
    }

    private void notifyUser(long userId, String message) {
        notificationService.notifyUsers(List.of(userId), NotificationType.TEAM_INVITATION, message, "/invitations");
    }

    private long firstNotificationId(String token) throws Exception {
        String body = getInbox(token).andReturn().getResponse().getContentAsString();
        return ((Number) JsonPath.read(body, "$[0].id")).longValue();
    }

    private ResultActions getInbox(String token) throws Exception {
        return mockMvc.perform(get("/api/v1/notifications").header(HttpHeaders.AUTHORIZATION, "Bearer " + token));
    }

    private ResultActions countUnread(String token) throws Exception {
        return mockMvc.perform(get("/api/v1/notifications/unread-count")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + token));
    }

    private ResultActions markRead(String token, long notificationId) throws Exception {
        return mockMvc.perform(patch("/api/v1/notifications/{notificationId}/read", notificationId)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + token));
    }

    private ResultActions deleteNotification(String token, long notificationId) throws Exception {
        return mockMvc.perform(delete("/api/v1/notifications/{notificationId}", notificationId)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + token));
    }
}
