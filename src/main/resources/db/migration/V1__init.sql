-- V1__init.sql
CREATE TABLE dealer (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  code VARCHAR(64) NOT NULL UNIQUE,
  name VARCHAR(128) NOT NULL,
  active TINYINT(1) NOT NULL DEFAULT 1,
  created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP
);

CREATE TABLE app_user (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  username VARCHAR(64) NOT NULL UNIQUE,
  password_hash VARCHAR(120) NOT NULL,
  role VARCHAR(32) NOT NULL,
  dealer_id BIGINT NULL,
  active TINYINT(1) NOT NULL DEFAULT 1,
  created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  CONSTRAINT fk_user_dealer FOREIGN KEY (dealer_id) REFERENCES dealer(id)
);

CREATE TABLE device (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  product_key VARCHAR(64) NOT NULL,
  device_id VARCHAR(64) NOT NULL,
  secret_hash VARCHAR(120) NOT NULL,
  dealer_id BIGINT NULL,
  alias VARCHAR(128),
  online TINYINT(1) NOT NULL DEFAULT 0,
  last_seen_at TIMESTAMP NULL,
  last_telemetry_at TIMESTAMP NULL,
  created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  UNIQUE KEY uk_device (product_key, device_id),
  KEY idx_device_dealer (dealer_id),
  KEY idx_device_last_seen (last_seen_at),
  CONSTRAINT fk_device_dealer FOREIGN KEY (dealer_id) REFERENCES dealer(id)
);

CREATE TABLE device_data (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  device_id BIGINT NOT NULL,
  ts TIMESTAMP NOT NULL,
  type VARCHAR(32) NOT NULL,
  payload_json LONGTEXT NOT NULL,
  KEY idx_data_device_time (device_id, ts),
  KEY idx_data_type_time (type, ts),
  CONSTRAINT fk_data_device FOREIGN KEY (device_id) REFERENCES device(id)
);

CREATE TABLE device_command (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  device_id BIGINT NOT NULL,
  command VARCHAR(64) NOT NULL,
  params_json LONGTEXT NULL,
  sent_at TIMESTAMP NULL,
  status VARCHAR(16) NOT NULL DEFAULT 'PENDING',
  created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  KEY idx_cmd_device_time (device_id, created_at),
  CONSTRAINT fk_cmd_device FOREIGN KEY (device_id) REFERENCES device(id)
);

-- seed data
INSERT INTO dealer(code, name, active) VALUES ('D001', 'Dealer One', 1);

-- BCrypt hashes:
-- admin / Admin@123456
-- dealer1 / Dealer@123456
INSERT INTO app_user(username, password_hash, role, dealer_id, active) VALUES
('admin',  '$2b$10$swxuei.nGXjEM5RpfyQmt.OOQcx3RqcVC.KapHOZTgJOdcuAVg7u.', 'MANUFACTURER_ADMIN', NULL, 1),
('dealer1', '$2b$10$StIdKd/K6pn.Uq9HeNAUt.mmju.qN9DmggaC2zM//wu.Mk6b0Yu3i', 'DEALER_ADMIN', 1, 1);
