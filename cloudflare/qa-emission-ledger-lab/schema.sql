CREATE TABLE lab_reservations (
  round TEXT PRIMARY KEY CHECK (length(round) = 20 AND round GLOB 'lab-[0-9a-f]*' AND substr(round,5) NOT GLOB '*[^0-9a-f]*'),
  run_id TEXT NOT NULL UNIQUE,
  workflow_sha TEXT NOT NULL,
  candidate_sha TEXT NOT NULL,
  candidate_tree TEXT NOT NULL,
  receipt TEXT NOT NULL UNIQUE
) STRICT;
CREATE TRIGGER lab_no_replace BEFORE INSERT ON lab_reservations
WHEN EXISTS (SELECT 1 FROM lab_reservations WHERE round=NEW.round OR run_id=NEW.run_id OR receipt=NEW.receipt)
BEGIN SELECT RAISE(ABORT,'RESERVATION_EXISTS'); END;
CREATE TRIGGER lab_no_update BEFORE UPDATE ON lab_reservations
BEGIN SELECT RAISE(ABORT,'IMMUTABLE'); END;
CREATE TRIGGER lab_no_delete BEFORE DELETE ON lab_reservations
BEGIN SELECT RAISE(ABORT,'IMMUTABLE'); END;
