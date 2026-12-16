-- ============================================================================
-- FoodBridge – Food Waste Redistribution Platform
-- MySQL 8.0+ Relational Database Schema (Normalized 10-Entity Architecture)
-- ============================================================================

CREATE DATABASE IF NOT EXISTS foodbridge
  CHARACTER SET utf8mb4
  COLLATE utf8mb4_unicode_ci;

USE foodbridge;

-- 1. USERS (Core Identity & BCrypt Authentication)
CREATE TABLE IF NOT EXISTS users (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    full_name VARCHAR(120) NOT NULL,
    email VARCHAR(160) NOT NULL UNIQUE,
    password_hash VARCHAR(255) NOT NULL,
    role VARCHAR(20) NOT NULL,
    phone VARCHAR(30),
    address VARCHAR(255),
    city VARCHAR(80),
    active BOOLEAN NOT NULL DEFAULT TRUE,
    created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
    CONSTRAINT chk_users_role CHECK (role IN ('DONOR', 'NGO', 'VOLUNTEER', 'ADMIN'))
) ENGINE=InnoDB;

-- 2. DONORS (1:1 with users)
CREATE TABLE IF NOT EXISTS donors (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_id BIGINT NOT NULL UNIQUE,
    organization_name VARCHAR(160) NOT NULL,
    donor_type VARCHAR(80),
    fssai_number VARCHAR(80),
    bio VARCHAR(500),
    verification_status VARCHAR(20) NOT NULL DEFAULT 'VERIFIED',
    created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
    CONSTRAINT fk_donors_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE
) ENGINE=InnoDB;

-- 3. NGOS (1:1 with users)
CREATE TABLE IF NOT EXISTS ngos (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_id BIGINT NOT NULL UNIQUE,
    organization_name VARCHAR(160) NOT NULL,
    organization_type VARCHAR(80),
    registration_number VARCHAR(80),
    verification_details VARCHAR(600),
    verification_status VARCHAR(20) NOT NULL DEFAULT 'PENDING',
    preferred_categories VARCHAR(255),
    daily_capacity_servings INT NOT NULL DEFAULT 100,
    accepting_donations BOOLEAN NOT NULL DEFAULT TRUE,
    created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
    CONSTRAINT fk_ngos_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE,
    CONSTRAINT chk_ngos_capacity CHECK (daily_capacity_servings >= 1)
) ENGINE=InnoDB;

-- 4. VOLUNTEERS (1:1 with users)
CREATE TABLE IF NOT EXISTS volunteers (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_id BIGINT NOT NULL UNIQUE,
    vehicle_type VARCHAR(80),
    license_number VARCHAR(80),
    availability_status VARCHAR(20) NOT NULL DEFAULT 'AVAILABLE',
    verification_status VARCHAR(20) NOT NULL DEFAULT 'VERIFIED',
    created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
    CONSTRAINT fk_volunteers_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE
) ENGINE=InnoDB;

-- 5. FOOD_DONATIONS (Many:1 with donors, concurrency-protected)
CREATE TABLE IF NOT EXISTS food_donations (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    version BIGINT DEFAULT 0,
    donor_id BIGINT NOT NULL,
    title VARCHAR(160) NOT NULL,
    description VARCHAR(1500) NOT NULL,
    category VARCHAR(30) NOT NULL,
    dietary_type VARCHAR(30) NOT NULL,
    ingredients VARCHAR(500),
    allergens VARCHAR(255),
    total_servings INT NOT NULL,
    remaining_servings INT NOT NULL,
    estimated_weight_kg DOUBLE NOT NULL,
    quantity_label VARCHAR(80),
    pickup_address VARCHAR(255) NOT NULL,
    city VARCHAR(80) NOT NULL,
    latitude DOUBLE,
    longitude DOUBLE,
    pickup_window VARCHAR(120),
    storage_notes VARCHAR(255),
    image_url VARCHAR(500),
    prepared_at DATETIME(6) NOT NULL,
    expires_at DATETIME(6) NOT NULL,
    expiry_alert_sent BOOLEAN NOT NULL DEFAULT FALSE,
    status VARCHAR(30) NOT NULL DEFAULT 'AVAILABLE',
    created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
    CONSTRAINT fk_donations_donor FOREIGN KEY (donor_id) REFERENCES donors(id) ON DELETE CASCADE,
    CONSTRAINT chk_donations_servings CHECK (total_servings >= 1 AND remaining_servings >= 0 AND remaining_servings <= total_servings)
) ENGINE=InnoDB;

CREATE INDEX idx_donations_status_expires ON food_donations(status, expires_at);
CREATE INDEX idx_donations_city ON food_donations(city);

-- 6. DONATION_REQUESTS (Many:1 with food_donations & ngos)
CREATE TABLE IF NOT EXISTS donation_requests (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    donation_id BIGINT NOT NULL,
    ngo_id BIGINT NOT NULL,
    requested_servings INT NOT NULL,
    needs_volunteer BOOLEAN NOT NULL DEFAULT TRUE,
    dropoff_address VARCHAR(255) NOT NULL,
    dropoff_city VARCHAR(80),
    notes VARCHAR(500),
    status VARCHAR(30) NOT NULL DEFAULT 'PENDING',
    handover_code VARCHAR(12),
    rating INT,
    feedback_comment VARCHAR(500),
    created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
    CONSTRAINT fk_requests_donation FOREIGN KEY (donation_id) REFERENCES food_donations(id) ON DELETE CASCADE,
    CONSTRAINT fk_requests_ngo FOREIGN KEY (ngo_id) REFERENCES ngos(id) ON DELETE CASCADE,
    CONSTRAINT chk_requests_servings CHECK (requested_servings >= 1)
) ENGINE=InnoDB;

-- 7. VOLUNTEER_ASSIGNMENTS (1:1 with donation_requests, Many:1 with volunteers)
CREATE TABLE IF NOT EXISTS volunteer_assignments (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    request_id BIGINT NOT NULL UNIQUE,
    volunteer_id BIGINT,
    status VARCHAR(25) NOT NULL DEFAULT 'OPEN',
    assigned_at DATETIME(6),
    accepted_at DATETIME(6),
    notes VARCHAR(500),
    created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
    CONSTRAINT fk_assignments_request FOREIGN KEY (request_id) REFERENCES donation_requests(id) ON DELETE CASCADE,
    CONSTRAINT fk_assignments_volunteer FOREIGN KEY (volunteer_id) REFERENCES volunteers(id) ON DELETE SET NULL
) ENGINE=InnoDB;

-- 8. DELIVERIES (1:1 with volunteer_assignments)
CREATE TABLE IF NOT EXISTS deliveries (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    assignment_id BIGINT NOT NULL UNIQUE,
    status VARCHAR(30) NOT NULL DEFAULT 'OPEN',
    pickup_address VARCHAR(255),
    dropoff_address VARCHAR(255),
    city VARCHAR(80),
    estimated_distance_km DOUBLE,
    qr_verification_token VARCHAR(64),
    delivery_notes VARCHAR(500),
    picked_up_at DATETIME(6),
    delivered_at DATETIME(6),
    confirmed_at DATETIME(6),
    created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
    CONSTRAINT fk_deliveries_assignment FOREIGN KEY (assignment_id) REFERENCES volunteer_assignments(id) ON DELETE CASCADE
) ENGINE=InnoDB;

-- 9. NOTIFICATIONS (Many:1 with users)
CREATE TABLE IF NOT EXISTS notifications (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_id BIGINT NOT NULL,
    title VARCHAR(140) NOT NULL,
    message VARCHAR(500) NOT NULL,
    type VARCHAR(40),
    read_flag BOOLEAN NOT NULL DEFAULT FALSE,
    created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
    CONSTRAINT fk_notifications_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE
) ENGINE=InnoDB;

-- 10. FEEDBACKS (Many:1 with users, optional FKs to food_donations & donation_requests)
CREATE TABLE IF NOT EXISTS feedbacks (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_id BIGINT NOT NULL,
    donation_id BIGINT,
    request_id BIGINT,
    category VARCHAR(40) NOT NULL,
    subject VARCHAR(160) NOT NULL,
    message VARCHAR(1200) NOT NULL,
    rating INT,
    status VARCHAR(20) NOT NULL DEFAULT 'OPEN',
    admin_response VARCHAR(800),
    created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
    CONSTRAINT fk_feedbacks_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE,
    CONSTRAINT fk_feedbacks_donation FOREIGN KEY (donation_id) REFERENCES food_donations(id) ON DELETE SET NULL,
    CONSTRAINT fk_feedbacks_request FOREIGN KEY (request_id) REFERENCES donation_requests(id) ON DELETE SET NULL
) ENGINE=InnoDB;

-- Supporting Tables: Audit Logs & Public Contact Inquiries
CREATE TABLE IF NOT EXISTS activity_logs (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    actor_name VARCHAR(80) NOT NULL,
    actor_role VARCHAR(30) NOT NULL,
    action VARCHAR(80) NOT NULL,
    details VARCHAR(500) NOT NULL,
    created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6)
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS contact_messages (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    name VARCHAR(120) NOT NULL,
    email VARCHAR(160) NOT NULL,
    subject VARCHAR(160) NOT NULL,
    message VARCHAR(1500) NOT NULL,
    created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6)
) ENGINE=InnoDB;
