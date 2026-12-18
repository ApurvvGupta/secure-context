-- Run once as the setup owner after 02-history.sql.
BEGIN;
CREATE TABLE chat.quota (
    owner_name name PRIMARY KEY,
    started_at timestamptz NOT NULL DEFAULT '-infinity',
    requests integer NOT NULL DEFAULT 0 CHECK (requests >= 0)
);
INSERT INTO chat.quota(owner_name) VALUES ('sales_user'),('support_user'),('admin_user');
REVOKE ALL ON chat.quota FROM PUBLIC;
GRANT SELECT, UPDATE(started_at,requests) ON chat.quota TO sales_user,support_user,admin_user;
ALTER TABLE chat.quota ENABLE ROW LEVEL SECURITY;
ALTER TABLE chat.quota FORCE ROW LEVEL SECURITY;
CREATE POLICY own_quota ON chat.quota USING (owner_name=current_user)
    WITH CHECK (owner_name=current_user);
COMMIT;
