-- V1: Baseline schema for existing ReliefLink Partner Organization module tables
CREATE TABLE IF NOT EXISTS partner_organizations (
    id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
    name VARCHAR(150) NOT NULL,
    type VARCHAR(60) NOT NULL,
    contact_person VARCHAR(100) NOT NULL,
    phone VARCHAR(20) NOT NULL,
    service_area VARCHAR(150) NOT NULL,
    email VARCHAR(255) NOT NULL,
    rejection_reason VARCHAR(500),
    reviewed_by VARCHAR(255),
    reviewed_at DATETIME(6),
    verification_status VARCHAR(30) NOT NULL,
    created_at DATETIME(6) NOT NULL,
    updated_at DATETIME(6),
    CONSTRAINT uk_partner_email UNIQUE (email)
);

CREATE TABLE IF NOT EXISTS users (
    id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
    name VARCHAR(255) NOT NULL,
    email VARCHAR(255) NOT NULL,
    password_hash VARCHAR(255) NOT NULL,
    role VARCHAR(30) NOT NULL,
    enabled BIT(1) NOT NULL DEFAULT 1,
    partner_id BIGINT,
    created_at DATETIME(6) NOT NULL,
    updated_at DATETIME(6),
    CONSTRAINT uk_users_email UNIQUE (email),
    CONSTRAINT uk_users_partner_id UNIQUE (partner_id)
);

CREATE TABLE IF NOT EXISTS resource_offers (
    id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
    partner_id BIGINT NOT NULL,
    category VARCHAR(40) NOT NULL,
    quantity DECIMAL(15, 2) NOT NULL,
    available_quantity DECIMAL(15, 2) NOT NULL,
    unit VARCHAR(50) NOT NULL,
    area VARCHAR(150) NOT NULL,
    available_from DATETIME(6) NOT NULL,
    available_until DATETIME(6) NOT NULL,
    status VARCHAR(30) NOT NULL,
    created_at DATETIME(6) NOT NULL,
    updated_at DATETIME(6),
    version BIGINT,
    CONSTRAINT fk_offer_partner FOREIGN KEY (partner_id) REFERENCES partner_organizations(id)
);
