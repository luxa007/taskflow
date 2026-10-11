-- One schema per module. No foreign keys ever cross a schema boundary; modules reference each
-- other's records by ID only (see docs/database.md).
CREATE SCHEMA IF NOT EXISTS user_schema;
CREATE SCHEMA IF NOT EXISTS workspace_schema;
CREATE SCHEMA IF NOT EXISTS notification_schema;
