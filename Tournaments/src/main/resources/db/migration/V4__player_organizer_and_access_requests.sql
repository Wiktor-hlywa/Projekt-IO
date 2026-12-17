-- 1. laczymy role ORGANIZER i PLAYER w jedna: PLAYER_ORGANIZER
ALTER TABLE app_users DROP CONSTRAINT app_users_role_check;

UPDATE app_users SET role = 'PLAYER_ORGANIZER' WHERE role IN ('ORGANIZER', 'PLAYER');

ALTER TABLE app_users ADD CONSTRAINT app_users_role_check
    CHECK (role IN ('ADMIN', 'PLAYER_ORGANIZER', 'OBSERVER'));

-- 2. prosby o wglad w szczegoly turnieju (akceptuje organizator turnieju)
CREATE TABLE access_requests (
                                 id            BIGSERIAL PRIMARY KEY,
                                 tournament_id BIGINT NOT NULL REFERENCES tournaments(id) ON DELETE CASCADE,
                                 user_id       BIGINT NOT NULL REFERENCES app_users(id),
                                 status        VARCHAR(20) NOT NULL DEFAULT 'PENDING'
                                     CHECK (status IN ('PENDING', 'ACCEPTED', 'REJECTED')),
                                 UNIQUE (tournament_id, user_id)
);

ALTER TABLE access_requests ENABLE ROW LEVEL SECURITY;
