ALTER TABLE pickup_orders ADD COLUMN store_phone VARCHAR(24) NOT NULL DEFAULT '';
UPDATE pickup_orders SET store_phone = COALESCE(
  (SELECT a.phone FROM stores s JOIN merchant_applications a ON a.user_id=s.owner_id
   WHERE s.id=pickup_orders.store_id), '');
