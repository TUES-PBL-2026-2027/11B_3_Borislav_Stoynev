package com.brackethub.notification.event;

import com.brackethub.notification.entity.NotificationType;
import com.brackethub.notification.service.NotificationService;
import com.brackethub.tournament.api.event.MatchCompletedEvent;
import com.brackethub.tournament.api.event.RegistrationApprovedEvent;
import com.brackethub.tournament.api.event.RegistrationRejectedEvent;
import com.brackethub.tournament.api.event.TournamentCancelledEvent;
import com.brackethub.tournament.api.event.TournamentStartedEvent;
import java.util.List;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

@Component
public class TournamentNotificationListener {

    private final NotificationService notificationService;

    public TournamentNotificationListener(NotificationService notificationService) {
        this.notificationService = notificationService;
    }

    @EventListener
    public void onRegistrationApproved(RegistrationApprovedEvent event) {
        notificationService.notifyUsers(
                List.of(event.captainId()),
                NotificationType.REGISTRATION_APPROVED,
                "Team " + event.teamName() + " was approved for " + event.tournamentName(),
                tournamentPath(event.tournamentId())
        );
    }

    @EventListener
    public void onRegistrationRejected(RegistrationRejectedEvent event) {
        notificationService.notifyUsers(
                List.of(event.captainId()),
                NotificationType.REGISTRATION_REJECTED,
                "Team " + event.teamName() + " was not accepted to " + event.tournamentName(),
                tournamentPath(event.tournamentId())
        );
    }

    @EventListener
    public void onTournamentStarted(TournamentStartedEvent event) {
        notificationService.notifyUsers(
                event.captainIds(),
                NotificationType.TOURNAMENT_STARTED,
                event.tournamentName() + " has started",
                tournamentPath(event.tournamentId())
        );
    }

    @EventListener
    public void onTournamentCancelled(TournamentCancelledEvent event) {
        notificationService.notifyUsers(
                event.captainIds(),
                NotificationType.TOURNAMENT_CANCELLED,
                event.tournamentName() + " was cancelled",
                tournamentPath(event.tournamentId())
        );
    }

    @EventListener
    public void onMatchCompleted(MatchCompletedEvent event) {
        notificationService.notifyUsers(
                event.captainIds(),
                NotificationType.MATCH_COMPLETED,
                event.tournamentName() + ": " + event.teamAName() + " " + event.scoreA()
                        + " - " + event.scoreB() + " " + event.teamBName(),
                tournamentPath(event.tournamentId())
        );
    }

    private String tournamentPath(long tournamentId) {
        return "/tournaments/" + tournamentId;
    }
}
