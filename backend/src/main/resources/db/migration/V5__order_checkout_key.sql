ALTER TABLE pickup_orders ADD COLUMN checkout_key VARCHAR(80);
CREATE INDEX pickup_orders_checkout_idx ON pickup_orders(user_id, checkout_key);
