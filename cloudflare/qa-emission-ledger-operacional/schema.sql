CREATE TABLE qa_reservations (
  round INTEGER PRIMARY KEY CHECK(round BETWEEN 60 AND 2147483647),
  run_id TEXT NOT NULL UNIQUE CHECK(length(run_id) BETWEEN 1 AND 20 AND run_id NOT GLOB '*[^0-9]*' AND substr(run_id,1,1) BETWEEN '1' AND '9'),
  workflow_sha TEXT NOT NULL CHECK(length(workflow_sha)=40 AND workflow_sha NOT GLOB '*[^0-9a-f]*'),
  source_sha TEXT NOT NULL CHECK(length(source_sha)=40 AND source_sha NOT GLOB '*[^0-9a-f]*'),
  source_tree TEXT NOT NULL CHECK(length(source_tree)=40 AND source_tree NOT GLOB '*[^0-9a-f]*'),
  marker_sha TEXT NOT NULL UNIQUE CHECK(length(marker_sha)=40 AND marker_sha NOT GLOB '*[^0-9a-f]*'),
  authorization_sha256 TEXT NOT NULL UNIQUE CHECK(length(authorization_sha256)=64 AND authorization_sha256 NOT GLOB '*[^0-9a-f]*'),
  reserved_at INTEGER NOT NULL CHECK(reserved_at>0),
  expires_at INTEGER NOT NULL CHECK(expires_at>reserved_at AND expires_at-reserved_at<=1800)
) STRICT;

CREATE TABLE qa_signing_claims (
  round INTEGER PRIMARY KEY REFERENCES qa_reservations(round),
  run_id TEXT NOT NULL UNIQUE,
  marker_sha TEXT NOT NULL UNIQUE,
  unsigned_apk_sha256 TEXT NOT NULL CHECK(length(unsigned_apk_sha256)=64 AND unsigned_apk_sha256 NOT GLOB '*[^0-9a-f]*'),
  claimed_at INTEGER NOT NULL CHECK(claimed_at>0)
) STRICT;

CREATE TRIGGER qa_reservations_once BEFORE INSERT ON qa_reservations
WHEN EXISTS (SELECT 1 FROM qa_reservations WHERE round=NEW.round OR run_id=NEW.run_id
   OR marker_sha=NEW.marker_sha OR authorization_sha256=NEW.authorization_sha256)
BEGIN SELECT RAISE(ABORT,'RESERVATION_EXISTS'); END;

CREATE TRIGGER qa_signing_claims_once BEFORE INSERT ON qa_signing_claims
WHEN EXISTS (SELECT 1 FROM qa_signing_claims WHERE round=NEW.round OR run_id=NEW.run_id OR marker_sha=NEW.marker_sha)
BEGIN SELECT RAISE(ABORT,'SIGNING_CLAIM_EXISTS'); END;

CREATE TRIGGER qa_signing_claims_match BEFORE INSERT ON qa_signing_claims
WHEN NOT EXISTS (SELECT 1 FROM qa_reservations WHERE round=NEW.round AND run_id=NEW.run_id
   AND marker_sha=NEW.marker_sha AND NEW.claimed_at>=reserved_at AND NEW.claimed_at<expires_at)
BEGIN SELECT RAISE(ABORT,'RESERVATION_MISSING_OR_INVALID'); END;

CREATE TRIGGER qa_reservations_no_update BEFORE UPDATE ON qa_reservations
BEGIN SELECT RAISE(ABORT,'IMMUTABLE'); END;

CREATE TRIGGER qa_reservations_no_delete BEFORE DELETE ON qa_reservations
BEGIN SELECT RAISE(ABORT,'IMMUTABLE'); END;

CREATE TRIGGER qa_signing_claims_no_update BEFORE UPDATE ON qa_signing_claims
BEGIN SELECT RAISE(ABORT,'IMMUTABLE'); END;

CREATE TRIGGER qa_signing_claims_no_delete BEFORE DELETE ON qa_signing_claims
BEGIN SELECT RAISE(ABORT,'IMMUTABLE'); END;
