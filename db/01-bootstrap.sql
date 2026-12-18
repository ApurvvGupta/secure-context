-- Fresh, empty secure_context database and new roles ONLY. Run as setup owner.
BEGIN;
CREATE ROLE sales_user LOGIN NOSUPERUSER NOCREATEROLE NOCREATEDB NOBYPASSRLS;
CREATE ROLE support_user LOGIN NOSUPERUSER NOCREATEROLE NOCREATEDB NOBYPASSRLS;
CREATE ROLE admin_user LOGIN NOSUPERUSER NOCREATEROLE NOCREATEDB NOBYPASSRLS;
CREATE SCHEMA business;
CREATE TABLE business.records (
    id bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    department varchar(20) NOT NULL,
    title varchar(200) NOT NULL,
    content text NOT NULL,
    record_date date NOT NULL DEFAULT CURRENT_DATE
);
INSERT INTO business.records(department,title,content,record_date) VALUES
('Sales','November Revenue','INR 2500000', DATE '2026-11-30'),
('Sales','Customer Growth','150 new customers', DATE '2026-11-30'),
('Support','Pending Tickets','42', DATE '2026-11-30'),
('Support','Resolution Rate','96%', DATE '2026-11-30'),
('Finance','Operating Expenses','INR 1200000', DATE '2026-11-30'),
('Finance','Salary Budget','INR 800000', DATE '2026-11-30'),
('HR','Employee Headcount','240', DATE '2026-11-30'),
('HR','Recruitment Pipeline','18 open positions', DATE '2026-11-30'),
('HR','Employee Attrition','8%', DATE '2026-11-30'),
('Operations','Order Fulfilment','98%', DATE '2026-11-30'),
('Operations','Warehouse Capacity','76%', DATE '2026-11-30'),
('Operations','Logistics Cost','INR 350000', DATE '2026-11-30'),
-- Synthetic comparisons. Annual totals are separate facts, never inferred from a partial year.
('Sales','November Revenue','INR 2000000', DATE '2025-11-30'),
('Sales','October Revenue','INR 2400000', DATE '2026-10-31'),
('Sales','Customer Growth','120 new customers', DATE '2025-11-30'),
('Support','Pending Tickets','50', DATE '2025-11-30'),
('Support','Resolution Rate','90%', DATE '2025-11-30'),
('Finance','Operating Expenses','INR 1000000', DATE '2025-11-30'),
('Sales','Annual Revenue','INR 20000000', DATE '2024-12-31'),
('Sales','Annual Revenue','INR 24000000', DATE '2025-12-31');
REVOKE ALL ON SCHEMA business FROM PUBLIC;
REVOKE ALL ON business.records FROM PUBLIC;
GRANT USAGE ON SCHEMA business TO sales_user, support_user, admin_user;
GRANT SELECT ON business.records TO sales_user, support_user, admin_user;
ALTER TABLE business.records ENABLE ROW LEVEL SECURITY;
ALTER TABLE business.records FORCE ROW LEVEL SECURITY;
CREATE POLICY sales_policy ON business.records FOR SELECT TO sales_user USING (department = 'Sales');
CREATE POLICY support_policy ON business.records FOR SELECT TO support_user USING (department = 'Support');
CREATE POLICY admin_policy ON business.records FOR SELECT TO admin_user USING (true);
COMMIT;
