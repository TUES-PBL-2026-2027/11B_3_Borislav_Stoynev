package com.brackethub.notification.event;

import com.brackethub.notification.entity.NotificationType;
import com.brackethub.notification.service.NotificationService;
import com.brackethub.team.api.event.TeamInvitationCreatedEvent;
import java.util.List;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

@Component
public class TeamNotificationListener {

    private final NotificationService notificationService;

    public TeamNotificationListener(NotificationService notificationService) {
        this.notificationService = notificationService;
    }

    @EventListener
    public void onTeamInvitationCreated(TeamInvitationCreatedEvent event) {
        notificationService.notifyUsers(
                List.of(event.invitedUserId()),
                NotificationType.TEAM_INVITATION,
                "You have been invited to join team " + event.teamName(),
                "/invitations"
        );
    }
}
