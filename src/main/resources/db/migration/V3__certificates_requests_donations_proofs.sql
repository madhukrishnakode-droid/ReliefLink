-- V3: NGO certificate columns, disaster resource requests, NGO donations, and distribution proofs

SET @s = (SELECT IF(COUNT(*) = 0, 'ALTER TABLE partner_organizations ADD COLUMN certificate_number VARCHAR(120)', 'SELECT 1')
          FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'partner_organizations' AND COLUMN_NAME = 'certificate_number');
PREPARE stmt FROM @s; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @s = (SELECT IF(COUNT(*) = 0, 'ALTER TABLE partner_organizations ADD COLUMN certificate_file_name VARCHAR(255)', 'SELECT 1')
          FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'partner_organizations' AND COLUMN_NAME = 'certificate_file_name');
PREPARE stmt FROM @s; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @s = (SELECT IF(COUNT(*) = 0, 'ALTER TABLE partner_organizations ADD COLUMN certificate_content_type VARCHAR(100)', 'SELECT 1')
          FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'partner_organizations' AND COLUMN_NAME = 'certificate_content_type');
PREPARE stmt FROM @s; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @s = (SELECT IF(COUNT(*) = 0, 'ALTER TABLE partner_organizations ADD COLUMN certificate_storage_path VARCHAR(500)', 'SELECT 1')
          FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'partner_organizations' AND COLUMN_NAME = 'certificate_storage_path');
PREPARE stmt FROM @s; EXECUTE stmt; DEALLOCATE PREPARE stmt;

CREATE TABLE IF NOT EXISTS resource_requests (
    id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
    title VARCHAR(150) NOT NULL,
    category VARCHAR(40) NOT NULL,
    place VARCHAR(150) NOT NULL,
    disaster_type VARCHAR(100),
    urgency VARCHAR(20) NOT NULL,
    description VARCHAR(1000),
    required_quantity DECIMAL(15, 2) NOT NULL,
    remaining_quantity DECIMAL(15, 2) NOT NULL,
    unit VARCHAR(50) NOT NULL,
    needed_by DATETIME(6),
    status VARCHAR(30) NOT NULL,
    created_by_email VARCHAR(255) NOT NULL,
    created_by_name VARCHAR(150),
    created_at DATETIME(6) NOT NULL,
    updated_at DATETIME(6),
    version BIGINT,
    INDEX idx_req_status_category (status, category),
    INDEX idx_req_place (place),
    CONSTRAINT chk_req_quantity_positive CHECK (required_quantity > 0),
    CONSTRAINT chk_req_remaining_bounds CHECK (remaining_quantity >= 0 AND remaining_quantity <= required_quantity)
);

CREATE TABLE IF NOT EXISTS resource_donations (
    id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
    request_id BIGINT NOT NULL,
    partner_id BIGINT NOT NULL,
    offer_id BIGINT,
    donated_quantity DECIMAL(15, 2) NOT NULL,
    unit VARCHAR(50) NOT NULL,
    notes VARCHAR(500),
    volunteer_name VARCHAR(150),
    status VARCHAR(30) NOT NULL,
    proof_image_file_name VARCHAR(255),
    proof_image_content_type VARCHAR(100),
    proof_image_path VARCHAR(500),
    proof_notes VARCHAR(500),
    proof_uploaded_by VARCHAR(255),
    proof_uploaded_at DATETIME(6),
    created_at DATETIME(6) NOT NULL,
    updated_at DATETIME(6),
    CONSTRAINT fk_don_request FOREIGN KEY (request_id) REFERENCES resource_requests(id),
    CONSTRAINT fk_don_partner FOREIGN KEY (partner_id) REFERENCES partner_organizations(id),
    CONSTRAINT fk_don_offer FOREIGN KEY (offer_id) REFERENCES resource_offers(id),
    INDEX idx_don_request (request_id),
    INDEX idx_don_partner (partner_id),
    INDEX idx_don_status (status),
    CONSTRAINT chk_don_quantity_positive CHECK (donated_quantity > 0)
);
