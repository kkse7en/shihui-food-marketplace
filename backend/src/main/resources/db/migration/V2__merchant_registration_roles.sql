UPDATE users SET role='MERCHANT'
WHERE role='CUSTOMER' AND id IN (SELECT user_id FROM merchant_applications);
