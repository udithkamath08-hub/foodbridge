-- ============================================================================
-- FoodBridge – Development-Only Seed Script Reference
-- NOTE: In development mode (foodbridge.seed.enabled=true), Spring Boot's
-- DataSeeder automatically populates rich BCrypt-hashed sample accounts and
-- live workflow records if the database is empty.
-- Do NOT execute this script in a production database.
-- ============================================================================

USE foodbridge;

-- Sample BCrypt hashes below correspond ONLY to local development test accounts:
-- Admin:     admin@foodbridge.org     (Admin@123)
-- Donor:     donor@foodbridge.org     (Donor@123)
-- NGO:       ngo@foodbridge.org       (Ngo@123)
-- Volunteer: volunteer@foodbridge.org (Volunteer@123)

INSERT IGNORE INTO users (id, full_name, email, password_hash, role, phone, address, city, active, created_at, updated_at) VALUES
  (1, 'Meera Nair',    'admin@foodbridge.org',     '$2a$10$wW5/Y1M0K9b4cK0zR8Q8uO6rG7kX3v9yL2pQ1mN4bV6cX8zA1sD2e', 'ADMIN',     '+91-98000-00001', '100 Residency Road, Indiranagar', 'Bengaluru', TRUE, NOW(), NOW()),
  (2, 'Rohan Kapoor',  'donor@foodbridge.org',     '$2a$10$wW5/Y1M0K9b4cK0zR8Q8uO6rG7kX3v9yL2pQ1mN4bV6cX8zA1sD2e', 'DONOR',     '+91-98450-11223', '42 12th Main Road, Indiranagar',  'Bengaluru', TRUE, NOW(), NOW()),
  (3, 'Ananya Sharma', 'ngo@foodbridge.org',       '$2a$10$wW5/Y1M0K9b4cK0zR8Q8uO6rG7kX3v9yL2pQ1mN4bV6cX8zA1sD2e', 'NGO',       '+91-99001-44556', '210 Koramangala 4th Block',       'Bengaluru', TRUE, NOW(), NOW()),
  (4, 'Aarav Menon',   'volunteer@foodbridge.org', '$2a$10$wW5/Y1M0K9b4cK0zR8Q8uO6rG7kX3v9yL2pQ1mN4bV6cX8zA1sD2e', 'VOLUNTEER', '+91-97400-66778', 'HSR Layout Sector 2',             'Bengaluru', TRUE, NOW(), NOW());
