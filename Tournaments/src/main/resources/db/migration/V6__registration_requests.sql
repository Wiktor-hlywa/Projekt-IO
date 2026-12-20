CREATE TABLE registration_requests (
    id BIGSERIAL PRIMARY KEY,
    tournament_id BIGINT NOT NULL REFERENCES tournaments(id) ON DELETE CASCADE,
    requester_id BIGINT NOT NULL REFERENCES app_users(id) ON DELETE CASCADE,
    user_id BIGINT REFERENCES app_users(id),
    team_id BIGINT REFERENCES teams(id),
    status VARCHAR(20) NOT NULL DEFAULT 'PENDING'
        CHECK (status IN ('PENDING', 'ACCEPTED', 'REJECTED')),
    CONSTRAINT registration_requests_single_target
        CHECK ((user_id IS NOT NULL AND team_id IS NULL) OR (user_id IS NULL AND team_id IS NOT NULL))
);

CREATE UNIQUE INDEX registration_requests_tournament_user_unique
    ON registration_requests (tournament_id, user_id)
    WHERE user_id IS NOT NULL;

CREATE UNIQUE INDEX registration_requests_tournament_team_unique
    ON registration_requests (tournament_id, team_id)
    WHERE team_id IS NOT NULL;
