-- One-time additive migration by the setup owner, after restricted roles exist.
BEGIN;
CREATE SCHEMA chat;
REVOKE ALL ON SCHEMA chat FROM PUBLIC;
CREATE TABLE chat.turns (
    id uuid PRIMARY KEY,
    owner_name name NOT NULL DEFAULT current_user,
    created_at timestamptz NOT NULL DEFAULT clock_timestamp(),
    payload bytea NOT NULL CHECK (octet_length(payload) BETWEEN 29 AND 16384)
);
CREATE INDEX turns_owner_time ON chat.turns(owner_name, created_at DESC);
REVOKE ALL ON chat.turns FROM PUBLIC;
GRANT USAGE ON SCHEMA chat TO sales_user, support_user, admin_user;
GRANT SELECT, INSERT(id,payload), DELETE ON chat.turns TO sales_user, support_user, admin_user;
ALTER TABLE chat.turns ENABLE ROW LEVEL SECURITY;
ALTER TABLE chat.turns FORCE ROW LEVEL SECURITY;
CREATE POLICY read_own ON chat.turns FOR SELECT USING (owner_name = current_user);
CREATE POLICY add_own ON chat.turns FOR INSERT WITH CHECK (owner_name = current_user);
CREATE POLICY purge_own ON chat.turns FOR DELETE USING
    (owner_name = current_user AND created_at <= now() - interval '24 hours');
COMMIT;
