CREATE INDEX idx_notifications_recipient ON notification_schema.notifications (recipient_user_id, created_at);
