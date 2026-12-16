# FoodBridge — Food Waste Redistribution Platform

A complete, responsive **Java Full Stack** web application built with **Java 21, Spring Boot, Spring MVC, Spring Data JPA, Hibernate, Spring Security, MySQL, ZXing QR Codes, Spring Scheduler, HTML5, CSS3, Vanilla JavaScript, Bootstrap 5, and Chart.js**.

---

## Architecture & Layered Packages

```
backend/src/main/java/com/foodbridge/
├── config/       # SecurityConfig, DataSeeder, ExpiryScheduler
├── controller/   # Auth, Profile, FoodListing, FoodRequest, Delivery, Assignment, Ngo, QrCode, Complaint, Notification, Admin, Dashboard, PublicStats, FileUpload
├── dto/          # Strict Java 21 record DTOs (zero Jackson recursion)
├── entity/       # 10 normalized JPA Entities (@JsonIgnore on bidirectional refs)
├── enums/        # Role, ListingStatus, RequestStatus, DeliveryStatus, AssignmentStatus, FoodCategory, DietaryType, AvailabilityStatus, VerificationStatus
├── exception/    # ApiException & GlobalExceptionHandler
├── repository/   # Spring Data JPA Repositories (including PESSIMISTIC_WRITE locks)
├── security/     # JwtService, JwtAuthFilter, CustomUserDetailsService, AttemptLimiter
├── service/      # Business Logic + SmartMatchingService + ZXing QrCodeService + FileStorageService
└── FoodBridgeApplication.java

frontend/ (copied into JAR static/ by backend/pom.xml)
├── css/style.css           # Custom FoodBridge theme layered over Bootstrap 5
├── images/                 # SVG logo & fallback food artwork
├── js/api.js               # Centralized fetch utility (auto Bearer JWT, 401/403 redirect, Bootstrap toasts)
├── js/layout.js            # Shared Navbar, Notification Bell, Role-specific Sidebars, authenticated QR modal
└── pages/                  # 31 responsive HTML5 pages across Public, Donor, NGO, Volunteer, and Admin roles

database/
├── schema.sql              # MySQL 8.0+ relational DDL (10 normalized tables & constraints)
└── seed-dev.sql            # Development-only reference seed script (DataSeeder auto-seeds when foodbridge.seed.enabled=true)
```

---

## Running the Application

### Local Zero-Setup Mode (H2 SQL in MySQL Compatibility Mode)
```powershell
.\start-foodbridge.ps1
```
Open **http://localhost:8080**

### Dedicated MySQL 8 Server Mode
1. Initialize schema (optional — `spring.jpa.hibernate.ddl-auto=update` also creates tables automatically):
   ```bash
   mysql -u root -p < database/schema.sql
   ```
2. Configure environment variables (`DB_HOST`, `DB_PORT`, `DB_NAME`, `DB_USER`, `DB_PASS`, `FOODBRIDGE_JWT_SECRET`; see `backend/src/main/resources/application.properties.example`), then run:
   ```powershell
   .\start-foodbridge.ps1 -SpringProfile mysql
   ```

---

## Pre-Seeded Demo Accounts

| Role | Email | Password | Organization |
|---|---|---|---|
| **Donor** | `donor@foodbridge.org` | `Donor@123` | Saffron Courtyard Kitchen |
| **NGO** | `ngo@foodbridge.org` | `Ngo@123` | HopeHarvest Community Kitchen |
| **Pending NGO** | `caretrust@foodbridge.org` | `Ngo@123` | NourishAll Foundation *(awaiting Admin verification)* |
| **Volunteer** | `volunteer@foodbridge.org` | `Volunteer@123` | Aarav Menon |
| **Admin** | `admin@foodbridge.org` | `Admin@123` | FoodBridge HQ |

---

## Automated Tests

```powershell
cd backend
mvn test
```
`FoodBridgeIntegrationTest` validates end-to-end authentication, food listing creation (with preparation time & deadline), **ZXing PNG QR code generation**, NGO request/approval, Volunteer availability update + PIN-verified delivery, Complaints & Feedback resolution, concurrent overbooking protection, and Section 9 security/RBAC/rate-limiting controls.

---

## Security Architecture (Section 9)

- **Password Hashing:** `BCryptPasswordEncoder(12)` salted hashing; `passwordHash` and raw secrets are never serialized in DTO responses.
- **Stateless Authentication & RBAC:** Signed HS256 JWT Bearer tokens (`foodbridge.jwt.expiration-ms`, default 8 hours) with strict Spring Security route-level + service-layer ownership checks across `DONOR`, `NGO`, `VOLUNTEER`, and `ADMIN`.
- **Handover & QR Protection:** `/api/qr/request/{id}` requires authentication and restricts access to `ADMIN`, the owning `DONOR`, or the receiving `NGO` (`Cache-Control: no-store`). Volunteers verify handovers via the donor's 4-digit PIN or scanned QR token without pre-receiving secret codes from API responses.
- **Abuse & Input Protection:** `AttemptLimiter` throttles repeated failed logins and invalid handover PIN/QR attempts (`429 Too Many Requests`). `FileStorageService` validates image magic bytes (JPEG, PNG, GIF, WEBP), and `GlobalExceptionHandler` suppresses internal stack traces/error details on `500` responses.
- **Production Environment Variables:** Set a strong cryptographic `FOODBRIDGE_JWT_SECRET`, set `FOODBRIDGE_SEED_ENABLED=false` (disables dev seed accounts and hides the demo login helper in `login.html`), and configure `DB_HOST`, `DB_PORT`, `DB_NAME`, `DB_USER`, `DB_PASS` with `-SpringProfile mysql`. Keep `spring.h2.console.enabled=false`.

---

## API Testing Instructions

With FoodBridge running on `http://localhost:8080`, test the end-to-end REST flow using `curl` (or PowerShell `Invoke-RestMethod`):

1. **Authenticate (get JWT Bearer token):**
   ```bash
   TOKEN=$(curl -s -X POST http://localhost:8080/api/auth/login \
     -H "Content-Type: application/json" \
     -d '{"email":"donor@foodbridge.org","password":"Donor@123"}' | jq -r .token)
   ```
2. **Create a Food Donation & View Smart NGO Matches:**
   ```bash
   curl -s -X POST http://localhost:8080/api/donations \
     -H "Authorization: Bearer $TOKEN" \
     -H "Content-Type: application/json" \
     -d '{"title":"Evening Catering Surplus","description":"Freshly packed trays","category":"COOKED_MEALS","dietaryType":"VEGETARIAN","totalServings":40,"estimatedWeightKg":16.0,"pickupAddress":"42 Indiranagar","city":"Bengaluru","expiresAt":"2026-12-31T23:00:00"}'

   curl -s http://localhost:8080/api/donations/1/matches -H "Authorization: Bearer $TOKEN"
   ```
3. **NGO Request & Donor Approval (`POST /api/requests` -> `PUT /api/requests/{id}/accept`):**
   - Sign in as `ngo@foodbridge.org` (`Ngo@123`), post to `/api/requests` with `{"listingId":1,"requestedServings":15,"needsVolunteer":true,"dropoffAddress":"Koramangala"}`, then accept using the donor token on `PUT /api/requests/{id}/accept`.
4. **Volunteer Assignment & PIN-Verified Delivery:**
   - Sign in as `volunteer@foodbridge.org` (`Volunteer@123`), list open tasks via `GET /api/assignments`, claim with `PUT /api/assignments/{id}/accept`, mark picked up via `PUT /api/deliveries/{id}/pickup` passing `{"handoverCode":"<4-digit-PIN>"}`, and finalize via `PUT /api/deliveries/{id}/confirm`.
5. **Role Dashboards & Admin Verification:**
   - Query `GET /api/dashboard/donor`, `GET /api/dashboard/ngo`, `GET /api/dashboard/volunteer`, or `GET /api/dashboard/admin` with the matching role token, and verify NGOs via `PUT /api/ngos/{id}/verify` (`{"status":"VERIFIED"}`) as Admin.
