-- Existing tournaments remain open unless an organizer selected another mode.
ALTER TABLE tournaments
ADD COLUMN openness varchar(20) NOT NULL DEFAULT 'OPEN'
CHECK (openness IN ('OPEN', 'CLOSED'));