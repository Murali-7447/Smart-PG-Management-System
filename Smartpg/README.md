# SmartPG — Hostel & PG Management System

Full-stack Hostel & Paying Guest (PG) management platform built with **Spring Boot 4.2 (Java 21)** and **React 19 + TypeScript + Vite + Tailwind CSS**.

---

## Project Structure

- `Smartpg/` — Spring Boot REST API, JPA entities, JWT + RBAC security, Razorpay Standard Checkout integration, scheduled billing/reminders, and H2-isolated integration test suite.
- `smartpg-frontend/` — React + TypeScript SPA with role-based views (`ROLE_ADMIN`, `ROLE_WARDEN`, `ROLE_TENANT`).

---

## Core Modules

1. **Authentication & RBAC (`ROLE_ADMIN`, `ROLE_WARDEN`, `ROLE_TENANT`)**
   - JWT authentication, BCrypt password hashing, and public `/api/v1/auth/register` locked to `ROLE_TENANT`.
   - Admin-only Staff/Warden management (`/api/v1/staff/wardens`).
2. **Properties, Rooms & Beds Inventory**
   - Multi-property management, sharing types (`SINGLE`, `DOUBLE`, `TRIPLE`, `FOUR_SHARING`), auto-generated bed codes, and `OCCUPIED` bed encapsulation guards.
3. **Tenant Onboarding, KYC & Bed Allocations**
   - Resident onboarding, KYC verification (`PENDING`, `VERIFIED`, `REJECTED`), single-active-allocation enforcement, and move-out lifecycle.
4. **Billing, Strict Full-Amount Payments & Razorpay Checkout**
   - Automatic monthly invoice generation (`MonthlyInvoiceScheduler`: `0 5 0 1 * *` IST + startup catch-up) and manual override.
   - Strict full-amount-only payments (rejects partial and overpayment), Razorpay Standard Checkout (order creation + HMAC-SHA256 verification), Owner one-click Cash Paid, and post-payment WhatsApp + in-app receipts.
5. **Fee Due Reminders & In-App Notifications**
   - Daily `FeeReminderScheduler` (`0 0 9 * * *` IST) with tiered reminders, same-day anti-spam guard, and topbar `NotificationBell`.
6. **Notice-Period & Security Deposit Exit Settlement**
   - Notice initiation/withdrawal, upcoming vacancies, settlement preview, unpaid invoice auto-adjustment, short-notice penalty/waiver, and refund tracking.
7. **Mess Management**
   - Property-wise weekly menu, meal opt-out with `Asia/Kolkata` cutoff guards, multi-day hometown skip, live kitchen headcount, and consecutive-day mess rebate eligibility calculator.
8. **Complaints & Property-Isolated Notice Board**
   - Maintenance ticketing and global/property-scoped notices.

---

## Setup & Running Locally

### 1. Backend (`Smartpg`)
1. Copy `src/main/resources/application-example.properties` to `src/main/resources/application.properties` and fill in your MySQL, JWT, and Razorpay test credentials (or set `RAZORPAY_KEY_ID` and `RAZORPAY_KEY_SECRET` environment variables).
2. Ensure MySQL 8 is running with database `smart_pg_db`.
3. Run the backend:
   ```bash
   ./mvnw spring-boot:run
   ```
4. Run the isolated H2 integration test suite (does not touch `smart_pg_db`):
   ```bash
   ./mvnw test
   ```

### 2. Frontend (`smartpg-frontend`)
1. Configure `.env` with `VITE_API_BASE_URL=http://localhost:8080/api/v1`.
2. Install dependencies and start the dev server:
   ```bash
   npm install
   npm run dev
   ```
3. Typecheck and production build:
   ```bash
   npx tsc --noEmit && npm run build
   ```

---

## Demo Credentials (Seeded by `DataSeeder` on Empty DB)
- **Admin**: `admin@smartpg.com` / `Password@123`
- **Warden**: `warden@smartpg.com` / `Password@123`
- **Tenants**: `rahul@smartpg.com`, `ananya@smartpg.com`, `vikram@smartpg.com` / `Password@123`
