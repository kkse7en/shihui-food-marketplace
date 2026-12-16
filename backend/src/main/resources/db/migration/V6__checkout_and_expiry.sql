ALTER TABLE pickup_orders ADD COLUMN request_digest CHAR(64);
CREATE INDEX idx_order_expiry ON pickup_orders(status, pickup_end, id);
CREATE INDEX idx_order_store_history ON pickup_orders(store_id, created_at, id);
CREATE INDEX idx_order_user_history ON pickup_orders(user_id, created_at, id);
ALTER TABLE notifications ADD COLUMN sequence_no BIGINT AUTO_INCREMENT UNIQUE;
CREATE INDEX idx_notification_history ON notifications(user_id, sequence_no);
