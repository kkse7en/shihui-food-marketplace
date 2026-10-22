CREATE TABLE users (
 id VARCHAR(40) PRIMARY KEY, username VARCHAR(32) NOT NULL UNIQUE,
 password_hash VARCHAR(100) NOT NULL, display_name VARCHAR(40) NOT NULL,
 role VARCHAR(12) NOT NULL, created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);
CREATE TABLE categories (
 id VARCHAR(64) PRIMARY KEY, name VARCHAR(18) NOT NULL UNIQUE, description VARCHAR(60) NOT NULL, sort_order INT NOT NULL DEFAULT 100
);
CREATE TABLE merchant_applications (
 id VARCHAR(40) PRIMARY KEY, user_id VARCHAR(40) NOT NULL UNIQUE, shop_name VARCHAR(40) NOT NULL,
 contact_name VARCHAR(20) NOT NULL, phone VARCHAR(24) NOT NULL, category_id VARCHAR(64) NOT NULL,
 address VARCHAR(120) NOT NULL, status VARCHAR(12) NOT NULL, note VARCHAR(200) NOT NULL DEFAULT '',
 submitted_at TIMESTAMP NOT NULL, FOREIGN KEY(user_id) REFERENCES users(id), FOREIGN KEY(category_id) REFERENCES categories(id)
);
CREATE TABLE stores (
 id VARCHAR(40) PRIMARY KEY, owner_id VARCHAR(40) NOT NULL UNIQUE, name VARCHAR(40) NOT NULL,
 address VARCHAR(120) NOT NULL, FOREIGN KEY(owner_id) REFERENCES users(id)
);
CREATE TABLE application_reviews (
 id VARCHAR(40) PRIMARY KEY, application_id VARCHAR(40) NOT NULL, reviewer_id VARCHAR(40) NOT NULL,
 decision VARCHAR(12) NOT NULL, note VARCHAR(200) NOT NULL, created_at TIMESTAMP NOT NULL,
 FOREIGN KEY(application_id) REFERENCES merchant_applications(id), FOREIGN KEY(reviewer_id) REFERENCES users(id)
);
CREATE TABLE offers (
 id VARCHAR(40) PRIMARY KEY, store_id VARCHAR(40) NOT NULL, category_id VARCHAR(64) NOT NULL,
 name VARCHAR(60) NOT NULL, description VARCHAR(500) NOT NULL, unit VARCHAR(30) NOT NULL,
 price DECIMAL(10,2) NOT NULL, original_price DECIMAL(10,2) NOT NULL, stock INT NOT NULL,
 pickup_start TIMESTAMP NOT NULL, pickup_end TIMESTAMP NOT NULL, image VARCHAR(1000) NOT NULL DEFAULT '',
 featured BOOLEAN NOT NULL DEFAULT FALSE, surprise BOOLEAN NOT NULL DEFAULT FALSE,
 status VARCHAR(12) NOT NULL DEFAULT 'active', version BIGINT NOT NULL DEFAULT 0,
 created_at TIMESTAMP NOT NULL, FOREIGN KEY(store_id) REFERENCES stores(id), FOREIGN KEY(category_id) REFERENCES categories(id),
 CONSTRAINT ck_offer_stock CHECK(stock >= 0), CONSTRAINT ck_offer_price CHECK(price > 0 AND original_price >= price),
 CONSTRAINT ck_pickup_window CHECK(pickup_end > pickup_start)
);
CREATE INDEX idx_offer_catalog ON offers(status, pickup_end, category_id);
CREATE TABLE pickup_orders (
 id VARCHAR(40) PRIMARY KEY, user_id VARCHAR(40) NOT NULL, store_id VARCHAR(40) NOT NULL,
 store_name VARCHAR(40) NOT NULL, address VARCHAR(120) NOT NULL,
 pickup_start TIMESTAMP NOT NULL, pickup_end TIMESTAMP NOT NULL, created_at TIMESTAMP NOT NULL,
 status VARCHAR(12) NOT NULL, pickup_code VARCHAR(6) NOT NULL, verify_attempts INT NOT NULL DEFAULT 0,
 verify_locked_until TIMESTAMP NULL, request_key VARCHAR(80) NOT NULL,
 UNIQUE(user_id, request_key), FOREIGN KEY(user_id) REFERENCES users(id), FOREIGN KEY(store_id) REFERENCES stores(id)
);
CREATE INDEX idx_order_store ON pickup_orders(store_id, status, created_at);
CREATE INDEX idx_order_user ON pickup_orders(user_id, created_at);
CREATE TABLE order_lines (
 id VARCHAR(40) PRIMARY KEY, order_id VARCHAR(40) NOT NULL, offer_id VARCHAR(40) NOT NULL,
 category_id VARCHAR(64) NOT NULL, name VARCHAR(60) NOT NULL, unit VARCHAR(30) NOT NULL,
 price DECIMAL(10,2) NOT NULL, quantity INT NOT NULL, image VARCHAR(1000) NOT NULL,
 FOREIGN KEY(order_id) REFERENCES pickup_orders(id), FOREIGN KEY(offer_id) REFERENCES offers(id),
 CONSTRAINT ck_line_quantity CHECK(quantity > 0)
);
CREATE TABLE pickup_verifications (
 id VARCHAR(40) PRIMARY KEY, order_id VARCHAR(40) NOT NULL UNIQUE, operator_id VARCHAR(40) NOT NULL, created_at TIMESTAMP NOT NULL,
 FOREIGN KEY(order_id) REFERENCES pickup_orders(id), FOREIGN KEY(operator_id) REFERENCES users(id)
);
CREATE TABLE notifications (
 id VARCHAR(40) PRIMARY KEY, user_id VARCHAR(40) NOT NULL, title VARCHAR(80) NOT NULL,
 message VARCHAR(300) NOT NULL, link VARCHAR(80) NOT NULL, is_read BOOLEAN NOT NULL DEFAULT FALSE, created_at TIMESTAMP NOT NULL,
 FOREIGN KEY(user_id) REFERENCES users(id)
);
CREATE INDEX idx_notifications_user ON notifications(user_id, is_read, created_at);
CREATE TABLE favorites (
 user_id VARCHAR(40) NOT NULL, offer_id VARCHAR(40) NOT NULL, PRIMARY KEY(user_id, offer_id),
 FOREIGN KEY(user_id) REFERENCES users(id), FOREIGN KEY(offer_id) REFERENCES offers(id) ON DELETE CASCADE
);
