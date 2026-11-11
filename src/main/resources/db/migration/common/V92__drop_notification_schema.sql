-- The in-process Notification module is gone: notifications now live in the Notification service's
-- own database. Drops the temporary table and the schema (V90, V91 stay as they are: applied
-- migrations are never edited). The PostgreSQL-only index from V91 is dropped with its table.
DROP TABLE notification_schema.notifications;
DROP SCHEMA notification_schema;
