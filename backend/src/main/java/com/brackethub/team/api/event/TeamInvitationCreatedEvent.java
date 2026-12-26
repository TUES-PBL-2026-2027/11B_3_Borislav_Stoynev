package com.brackethub.team.api.event;

public record TeamInvitationCreatedEvent(
        long invitedUserId,
        String teamName
) {
}
