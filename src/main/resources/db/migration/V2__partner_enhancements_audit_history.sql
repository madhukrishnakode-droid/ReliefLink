-- V2: Verification history, audit logging, optional partner/offer fields, indexes, and quantity constraints

CREATE TABLE IF NOT EXISTS partner_verification_history (
    id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
    partner_id BIGINT NOT NULL,
    previous_status VARCHAR(30) NOT NULL,
    new_status VARCHAR(30) NOT NULL,
    reason VARCHAR(500),
    reviewed_by VARCHAR(255) NOT NULL,
    reviewed_at DATETIME(6) NOT NULL,
    CONSTRAINT fk_pvh_partner FOREIGN KEY (partner_id) REFERENCES partner_organizations(id),
    INDEX idx_pvh_partner_reviewed (partner_id, reviewed_at)
);

CREATE TABLE IF NOT EXISTS audit_events (
    id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
    actor_id BIGINT,
    actor_email VARCHAR(255) NOT NULL,
    entity_type VARCHAR(100) NOT NULL,
    entity_id BIGINT NOT NULL,
    action VARCHAR(100) NOT NULL,
    description VARCHAR(1000) NOT NULL,
    created_at DATETIME(6) NOT NULL,
    INDEX idx_audit_entity (entity_type, entity_id),
    INDEX idx_audit_actor (actor_id),
    INDEX idx_audit_created_at (created_at)
);

-- Safely add optional columns on partner_organizations if missing
SET @s = (SELECT IF(COUNT(*) = 0, 'ALTER TABLE partner_organizations ADD COLUMN registration_number VARCHAR(100)', 'SELECT 1')
          FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'partner_organizations' AND COLUMN_NAME = 'registration_number');
PREPARE stmt FROM @s; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @s = (SELECT IF(COUNT(*) = 0, 'ALTER TABLE partner_organizations ADD COLUMN description VARCHAR(1000)', 'SELECT 1')
          FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'partner_organizations' AND COLUMN_NAME = 'description');
PREPARE stmt FROM @s; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @s = (SELECT IF(COUNT(*) = 0, 'ALTER TABLE partner_organizations ADD COLUMN website VARCHAR(255)', 'SELECT 1')
          FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'partner_organizations' AND COLUMN_NAME = 'website');
PREPARE stmt FROM @s; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @s = (SELECT IF(COUNT(*) = 0, 'ALTER TABLE partner_organizations ADD COLUMN verification_document_ref VARCHAR(500)', 'SELECT 1')
          FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'partner_organizations' AND COLUMN_NAME = 'verification_document_ref');
PREPARE stmt FROM @s; EXECUTE stmt; DEALLOCATE PREPARE stmt;

-- Safely add title and description on resource_offers if missing
SET @s = (SELECT IF(COUNT(*) = 0, 'ALTER TABLE resource_offers ADD COLUMN title VARCHAR(150)', 'SELECT 1')
          FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'resource_offers' AND COLUMN_NAME = 'title');
PREPARE stmt FROM @s; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @s = (SELECT IF(COUNT(*) = 0, 'ALTER TABLE resource_offers ADD COLUMN description VARCHAR(1000)', 'SELECT 1')
          FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'resource_offers' AND COLUMN_NAME = 'description');
PREPARE stmt FROM @s; EXECUTE stmt; DEALLOCATE PREPARE stmt;

-- Safely add search/filter indexes if missing
SET @s = (SELECT IF(COUNT(*) = 0, 'CREATE INDEX idx_partner_verification_status ON partner_organizations(verification_status)', 'SELECT 1')
          FROM information_schema.STATISTICS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'partner_organizations' AND INDEX_NAME = 'idx_partner_verification_status');
PREPARE stmt FROM @s; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @s = (SELECT IF(COUNT(*) = 0, 'CREATE INDEX idx_partner_service_area ON partner_organizations(service_area)', 'SELECT 1')
          FROM information_schema.STATISTICS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'partner_organizations' AND INDEX_NAME = 'idx_partner_service_area');
PREPARE stmt FROM @s; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @s = (SELECT IF(COUNT(*) = 0, 'CREATE INDEX idx_offer_partner_status ON resource_offers(partner_id, status)', 'SELECT 1')
          FROM information_schema.STATISTICS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'resource_offers' AND INDEX_NAME = 'idx_offer_partner_status');
PREPARE stmt FROM @s; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @s = (SELECT IF(COUNT(*) = 0, 'CREATE INDEX idx_offer_category_status_area ON resource_offers(category, status, area)', 'SELECT 1')
          FROM information_schema.STATISTICS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'resource_offers' AND INDEX_NAME = 'idx_offer_category_status_area');
PREPARE stmt FROM @s; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @s = (SELECT IF(COUNT(*) = 0, 'CREATE INDEX idx_offer_available_until ON resource_offers(available_until)', 'SELECT 1')
          FROM information_schema.STATISTICS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'resource_offers' AND INDEX_NAME = 'idx_offer_available_until');
PREPARE stmt FROM @s; EXECUTE stmt; DEALLOCATE PREPARE stmt;

-- Safely add quantity integrity CHECK constraints if missing
SET @s = (SELECT IF(COUNT(*) = 0, 'ALTER TABLE resource_offers ADD CONSTRAINT chk_offer_quantity_positive CHECK (quantity > 0)', 'SELECT 1')
          FROM information_schema.TABLE_CONSTRAINTS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'resource_offers' AND CONSTRAINT_NAME = 'chk_offer_quantity_positive');
PREPARE stmt FROM @s; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @s = (SELECT IF(COUNT(*) = 0, 'ALTER TABLE resource_offers ADD CONSTRAINT chk_offer_available_bounds CHECK (available_quantity >= 0 AND available_quantity <= quantity)', 'SELECT 1')
          FROM information_schema.TABLE_CONSTRAINTS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'resource_offers' AND CONSTRAINT_NAME = 'chk_offer_available_bounds');
PREPARE stmt FROM @s; EXECUTE stmt; DEALLOCATE PREPARE stmt;
