package com.brackethub.tournament.dto.request;

import com.brackethub.tournament.api.TournamentFormat;
import com.brackethub.tournament.entity.TournamentSettings;
import com.brackethub.util.Texts;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import java.time.OffsetDateTime;

public record TournamentRequest(
        @NotNull Long sportId,
        @NotBlank @Size(max = 120) String name,
        @Size(max = 2000) String description,
        @NotNull TournamentFormat format,
        @NotNull Integer capacity,
        @NotNull @Positive Integer minTeamSize,
        @NotNull @Positive Integer maxTeamSize,
        @NotNull OffsetDateTime registrationDeadline,
        @NotNull OffsetDateTime plannedStartAt
) {

    public TournamentRequest {
        name = Texts.strip(name);
        description = Texts.stripToNull(description);
    }

    public TournamentSettings toSettings() {
        return new TournamentSettings(
                sportId,
                name,
                description,
                format,
                capacity,
                minTeamSize,
                maxTeamSize,
                registrationDeadline,
                plannedStartAt
        );
    }
}
