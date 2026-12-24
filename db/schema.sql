-- table users
CREATE TABLE users (
    user_id BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    username TEXT NOT NULL,
    email TEXT NOT NULL,
    password_hash TEXT NOT NULL,
    role TEXT NOT NULL DEFAULT 'USER',
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT users_username_check
        CHECK (username = btrim(username) AND char_length(username) BETWEEN 3 AND 40),
    CONSTRAINT users_email_check
        CHECK (email = btrim(email) AND char_length(email) BETWEEN 3 AND 254),
    CONSTRAINT users_password_hash_check
        CHECK (char_length(password_hash) BETWEEN 1 AND 255),
    CONSTRAINT users_role_check
        CHECK (role IN ('USER', 'ORGANIZER', 'ADMIN'))
);

CREATE UNIQUE INDEX uq_users_username_lower ON users (lower(username));
CREATE UNIQUE INDEX uq_users_email_lower ON users (lower(email));

-- table refresh_sessions
CREATE TABLE refresh_sessions (
    session_id BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    user_id BIGINT NOT NULL,
    token_hash TEXT NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    expires_at TIMESTAMPTZ NOT NULL,
    CONSTRAINT uq_refresh_sessions_token_hash UNIQUE (token_hash),
    CONSTRAINT fk_refresh_sessions_user_id
        FOREIGN KEY (user_id) REFERENCES users (user_id) ON DELETE CASCADE,
    CONSTRAINT refresh_sessions_expires_at_check CHECK (expires_at > created_at)
);

CREATE INDEX idx_refresh_sessions_user_id ON refresh_sessions (user_id);

-- table sports
CREATE TABLE sports (
    sport_id BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    name TEXT NOT NULL,
    CONSTRAINT uq_sports_name UNIQUE (name),
    CONSTRAINT sports_name_check
        CHECK (name = btrim(name) AND char_length(name) BETWEEN 1 AND 80)
);

-- table teams
CREATE TABLE teams (
    team_id BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    sport_id BIGINT NOT NULL,
    name TEXT NOT NULL,
    description TEXT,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    archived_at TIMESTAMPTZ DEFAULT NULL,
    CONSTRAINT uq_teams_sport_name UNIQUE (sport_id, name),
    CONSTRAINT fk_teams_sport_id
        FOREIGN KEY (sport_id) REFERENCES sports (sport_id) ON DELETE RESTRICT,
    CONSTRAINT teams_name_check
        CHECK (name = btrim(name) AND char_length(name) BETWEEN 1 AND 80),
    CONSTRAINT teams_description_check
        CHECK (char_length(description) <= 1000),
    CONSTRAINT teams_archived_at_check
        CHECK (archived_at >= created_at)
);


-- table team_members
CREATE TABLE team_members (
    team_id BIGINT NOT NULL,
    user_id BIGINT NOT NULL,
    role TEXT NOT NULL,
    joined_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (team_id, user_id),
    CONSTRAINT fk_team_members_team_id
        FOREIGN KEY (team_id) REFERENCES teams (team_id) ON DELETE CASCADE,
    CONSTRAINT fk_team_members_user_id
        FOREIGN KEY (user_id) REFERENCES users (user_id) ON DELETE NO ACTION,
    CONSTRAINT team_members_role_check CHECK (role IN ('CAPTAIN', 'MEMBER'))
);

CREATE UNIQUE INDEX uq_team_members_one_captain ON team_members (team_id) WHERE role = 'CAPTAIN';
CREATE INDEX idx_team_members_user_id ON team_members (user_id);


-- table team_invitations
CREATE TABLE team_invitations (
    invitation_id BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    team_id BIGINT NOT NULL,
    invited_user_id BIGINT NOT NULL,
    invited_by_user_id BIGINT NOT NULL,
    status TEXT NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    responded_at TIMESTAMPTZ,
    CONSTRAINT fk_team_invitations_team_id
        FOREIGN KEY (team_id) REFERENCES teams (team_id) ON DELETE CASCADE,
    CONSTRAINT fk_team_invitations_invited_user_id
        FOREIGN KEY (invited_user_id) REFERENCES users (user_id) ON DELETE NO ACTION,
    CONSTRAINT fk_team_invitations_invited_by_user_id
        FOREIGN KEY (invited_by_user_id) REFERENCES users (user_id) ON DELETE NO ACTION,
    CONSTRAINT team_invitations_status_check
        CHECK (status IN ('PENDING', 'ACCEPTED', 'REJECTED')),
    CONSTRAINT team_invitations_not_self_check
        CHECK (invited_user_id <> invited_by_user_id),
    CONSTRAINT team_invitations_response_check
        CHECK (
            (status = 'PENDING' AND responded_at IS NULL)
            OR (status <> 'PENDING' AND responded_at IS NOT NULL AND responded_at >= created_at)
        )
);

CREATE UNIQUE INDEX uq_team_invitations_pending
    ON team_invitations (team_id, invited_user_id) WHERE status = 'PENDING';
CREATE INDEX idx_team_invitations_invitee_status ON team_invitations (invited_user_id, status);


-- table tournaments
CREATE TABLE tournaments (
    tournament_id BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    organizer_id BIGINT NOT NULL,
    sport_id BIGINT NOT NULL,
    name TEXT NOT NULL,
    description TEXT DEFAULT NULL,
    format TEXT NOT NULL,
    capacity INTEGER NOT NULL,
    min_team_size INTEGER NOT NULL,
    max_team_size INTEGER NOT NULL,
    registration_deadline TIMESTAMPTZ NOT NULL,
    planned_start_at TIMESTAMPTZ NOT NULL,
    status TEXT NOT NULL DEFAULT 'DRAFT',
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_tournaments_organizer_id
        FOREIGN KEY (organizer_id) REFERENCES users (user_id) ON DELETE NO ACTION,
    CONSTRAINT fk_tournaments_sport_id
        FOREIGN KEY (sport_id) REFERENCES sports (sport_id) ON DELETE RESTRICT,
    CONSTRAINT tournaments_name_check
        CHECK (name = btrim(name) AND char_length(name) BETWEEN 1 AND 120),
    CONSTRAINT tournaments_description_check
        CHECK (char_length(description) <= 2000),
    CONSTRAINT tournaments_format_check
        CHECK (format IN ('SINGLE_ELIMINATION', 'ROUND_ROBIN')),
    CONSTRAINT tournaments_capacity_check
        CHECK (
            (format = 'SINGLE_ELIMINATION' AND capacity IN (4, 8, 16))
            OR (format = 'ROUND_ROBIN' AND capacity BETWEEN 3 AND 8)
        ),
    CONSTRAINT tournaments_team_size_check
        CHECK (min_team_size > 0 AND max_team_size >= min_team_size),
    CONSTRAINT tournaments_planned_start_check
        CHECK (planned_start_at >= registration_deadline),
    CONSTRAINT tournaments_status_check
        CHECK (status IN ('DRAFT', 'REGISTRATION_OPEN', 'IN_PROGRESS', 'COMPLETED', 'CANCELLED'))
);

CREATE INDEX idx_tournaments_organizer_id ON tournaments (organizer_id);
CREATE INDEX idx_tournaments_sport_status ON tournaments (sport_id, status);


-- table tournament_registrations
CREATE TABLE tournament_registrations (
    tournament_id BIGINT NOT NULL,
    team_id BIGINT NOT NULL,
    status TEXT NOT NULL DEFAULT 'PENDING',
    registered_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    reviewed_at TIMESTAMPTZ,
    PRIMARY KEY (tournament_id, team_id),
    CONSTRAINT fk_tournament_registrations_tournament_id
        FOREIGN KEY (tournament_id) REFERENCES tournaments (tournament_id) ON DELETE RESTRICT,
    CONSTRAINT fk_tournament_registrations_team_id
        FOREIGN KEY (team_id) REFERENCES teams (team_id) ON DELETE RESTRICT,
    CONSTRAINT tournament_registrations_status_check
        CHECK (status IN ('PENDING', 'APPROVED', 'REJECTED', 'WITHDRAWN')),
    CONSTRAINT tournament_registrations_pending_review_check
        CHECK (status <> 'PENDING' OR reviewed_at IS NULL),
    CONSTRAINT tournament_registrations_decision_review_check
        CHECK (status NOT IN ('APPROVED', 'REJECTED') OR reviewed_at IS NOT NULL),
    CONSTRAINT tournament_registrations_review_time_check
        CHECK (reviewed_at >= registered_at)
);

CREATE INDEX idx_tournament_registrations_team_id ON tournament_registrations (team_id);


-- table matches
CREATE TABLE matches (
    match_id BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    tournament_id BIGINT NOT NULL,
    round_number INTEGER NOT NULL,
    match_number INTEGER NOT NULL,
    team_a_id BIGINT,
    team_b_id BIGINT,
    score_a INTEGER,
    score_b INTEGER,
    status TEXT NOT NULL,
    next_match_id BIGINT,
    next_match_slot TEXT,
    scheduled_at TIMESTAMPTZ DEFAULT NULL,
    confirmed_at TIMESTAMPTZ,
    CONSTRAINT uq_matches_tournament_match UNIQUE (tournament_id, match_id),
    CONSTRAINT uq_matches_position UNIQUE (tournament_id, round_number, match_number),
    CONSTRAINT uq_matches_next_slot UNIQUE (next_match_id, next_match_slot),
    CONSTRAINT fk_matches_tournament_id
        FOREIGN KEY (tournament_id) REFERENCES tournaments (tournament_id) ON DELETE RESTRICT,
    CONSTRAINT fk_matches_team_a FOREIGN KEY (tournament_id, team_a_id)
        REFERENCES tournament_registrations (tournament_id, team_id) ON DELETE RESTRICT,
    CONSTRAINT fk_matches_team_b FOREIGN KEY (tournament_id, team_b_id)
        REFERENCES tournament_registrations (tournament_id, team_id) ON DELETE RESTRICT,
    CONSTRAINT fk_matches_next_match FOREIGN KEY (tournament_id, next_match_id)
        REFERENCES matches (tournament_id, match_id) ON DELETE NO ACTION,
    CONSTRAINT matches_round_number_check CHECK (round_number > 0),
    CONSTRAINT matches_match_number_check CHECK (match_number > 0),
    CONSTRAINT matches_score_a_check CHECK (score_a >= 0),
    CONSTRAINT matches_score_b_check CHECK (score_b >= 0),
    CONSTRAINT matches_status_check CHECK (status IN ('PENDING', 'READY', 'COMPLETED')),
    CONSTRAINT matches_next_match_slot_check CHECK (next_match_slot IN ('A', 'B')),
    CONSTRAINT matches_different_teams_check CHECK (team_a_id <> team_b_id),
    CONSTRAINT matches_state_check
        CHECK (
            (status = 'PENDING'
                AND (team_a_id IS NULL OR team_b_id IS NULL)
                AND score_a IS NULL AND score_b IS NULL AND confirmed_at IS NULL)
            OR (status = 'READY'
                AND team_a_id IS NOT NULL AND team_b_id IS NOT NULL
                AND score_a IS NULL AND score_b IS NULL AND confirmed_at IS NULL)
            OR (status = 'COMPLETED'
                AND team_a_id IS NOT NULL AND team_b_id IS NOT NULL
                AND score_a IS NOT NULL AND score_b IS NOT NULL AND confirmed_at IS NOT NULL)
        ),
    CONSTRAINT matches_next_match_pair_check
        CHECK ((next_match_id IS NULL AND next_match_slot IS NULL)
            OR (next_match_id IS NOT NULL AND next_match_slot IS NOT NULL)),
    CONSTRAINT matches_no_self_link_check CHECK (next_match_id <> match_id)
);

CREATE INDEX idx_matches_tournament_status ON matches (tournament_id, status);


-- table notifications
CREATE TABLE notifications (
    notification_id BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    user_id BIGINT NOT NULL,
    type TEXT NOT NULL,
    message TEXT NOT NULL,
    target_path TEXT NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    read_at TIMESTAMPTZ,
    CONSTRAINT fk_notifications_user_id
        FOREIGN KEY (user_id) REFERENCES users (user_id) ON DELETE NO ACTION,
    CONSTRAINT notifications_type_check
        CHECK (type IN ('REGISTRATION_APPROVED', 'REGISTRATION_REJECTED', 'MATCH_COMPLETED',
                        'TEAM_INVITATION', 'TOURNAMENT_STARTED', 'TOURNAMENT_CANCELLED')),
    CONSTRAINT notifications_message_check
        CHECK (char_length(message) BETWEEN 1 AND 1000),
    CONSTRAINT notifications_target_path_check
        CHECK (char_length(target_path) BETWEEN 1 AND 500
            AND target_path LIKE '/%'
            AND target_path NOT LIKE '//%'),
    CONSTRAINT notifications_read_at_check CHECK (read_at >= created_at)
);

CREATE INDEX idx_notifications_user_created ON notifications (user_id, created_at);