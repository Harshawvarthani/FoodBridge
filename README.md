# FoodBridge — Surplus Food Donation Platform

FoodBridge connects surplus food donors (restaurants, caterers, and households) with verified NGOs so fresh food is rescued and delivered before it expires.

## Tech Stack
- **Backend:** Java 21 (compatible with JDK 21–26), Spring Boot 4.2.0, Spring Web MVC, Spring Data JPA, Spring Security, Jakarta Bean Validation, Maven
- **Frontend:** HTML5, CSS3, Vanilla JavaScript (`fetch` API), served from Spring Boot's `src/main/resources/static`
- **Database:** MySQL 8 (`src/main/resources/sql/schema.sql`)

## Features & Business Rules
- **Roles:**
  - **Donor:** Register/login, create/edit/cancel listings, upload validated food photos (JPEG/PNG/WebP up to 5 MB), approve/reject NGO requests, confirm pickup using the NGO's 6-character pickup code.
  - **NGO:** Register/login, browse & filter active food listings (keyword, city, category, Veg/Non-Veg, Urgent < 2h), request food (verified NGOs only), view approved pickup codes & cancel requests (restoring `AVAILABLE` status if cancelled before expiry).
  - **Admin:** Verify or block NGOs and donors, view all listings, monitor statistics (meals saved, active listings, completed donations, expired donations, pending verifications). Admin cannot self-register.
- **Safety & Concurrency:**
  - Session-based authentication with BCrypt password hashing and CSRF (`XSRF-TOKEN` cookie + `X-XSRF-TOKEN` header).
  - Pessimistic row locking (`PESSIMISTIC_WRITE`) prevents concurrent double-approval on the same listing and automatically rejects competing pending requests.
  - Scheduled job (`@Scheduled(fixedRate = 60000)`) plus real-time API checks mark overdue listings as `EXPIRED`.

## Database Setup (MySQL 8)
1. Ensure MySQL 8 is running on `localhost:3306`.
2. Optionally execute `src/main/resources/sql/schema.sql` in MySQL Workbench (or let Hibernate create/update tables automatically in `foodbridge`).
3. Configure database credentials via environment variables:
   ```powershell
   $env:DB_URL="jdbc:mysql://localhost:3306/foodbridge?createDatabaseIfNotExist=true&useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=UTC"
   $env:DB_USERNAME="root"
   $env:DB_PASSWORD="your_mysql_password"
   ```

## Running the Application
```powershell
mvn spring-boot:run
```
Then open `http://localhost:8080` in your browser.

## Running Automated Tests
```powershell
mvn test
```
Tests run against an isolated H2 in-memory database (`MODE=MySQL`) and cover expiry scheduling/API checks, concurrent double-approval locking, CSRF protection, ownership isolation, and role permissions.

## Demo Accounts (Seeded Automatically When Database Is Empty)
| Role | Email | Password | Status |
|---|---|---|---|
| Admin | `admin@foodbridge.org` | `Admin@1234` | Verified |
| Donor (Restaurant) | `bistro@foodbridge.org` | `Donor@1234` | Verified |
| Donor (Individual) | `ananya@foodbridge.org` | `Donor@1234` | Verified |
| NGO (Verified) | `hopekitchen@foodbridge.org` | `Ngo@1234` | Verified |
| NGO (Verified) | `sevatrust@foodbridge.org` | `Ngo@1234` | Verified |
| NGO (Pending) | `newcare@foodbridge.org` | `Ngo@1234` | Pending Verification |

