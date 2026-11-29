# CarGarage – Car Care and Detailing Platform

[![Backend CI](https://github.com/saurabhdixit03/cargarage/actions/workflows/backend-ci.yml/badge.svg)](https://github.com/saurabhdixit03/cargarage/actions/workflows/backend-ci.yml)
[![Frontend CI](https://github.com/saurabhdixit03/cargarage/actions/workflows/frontend-ci.yml/badge.svg)](https://github.com/saurabhdixit03/cargarage/actions/workflows/frontend-ci.yml)

**Live demo: [cargarage-a16b.onrender.com](https://cargarage-a16b.onrender.com)**. It runs on a free plan that sleeps when idle, so the first visit can take about a minute to load.

CarGarage is a booking and management platform for a car care and detailing studio. Customers register their cars, book one or more services for a date and automatically receive the best offer available to them. The garage admin manages the service catalogue, processes bookings, runs discount campaigns and showcases facelift kits for specific car models.

This repository contains the **REST API** (Spring Boot) and the **web app** (React + TypeScript). Both ship together as one Docker image.

## Contents

- [Features](#features)
- [Business rules](#business-rules)
- [Booking life cycle](#booking-life-cycle)
- [Architecture and design](#architecture-and-design)
- [Web app](#web-app)
- [Deployment](#deployment)
- [Domain model](#domain-model)
- [Tech stack](#tech-stack)
- [API overview](#api-overview)
- [Getting started](#getting-started)
- [Testing](#testing)
- [Project structure](#project-structure)
- [Roadmap](#roadmap)

## Features

**Customers**
- Sign up and log in
- Manage their profile, password and cars
- Book several services for one car on one date
- Pay a deposit online to confirm a booking, refunded automatically if the booking is rejected or cancelled
- Reschedule or cancel an open booking
- View their booking history with the prices and discount applied at booking time
- See the offers available to them and the facelift kits that fit each of their cars

**Admin**
- Manage the service catalogue
- Review bookings by status and accept, reject or complete them
- Record payments taken at the studio by cash, UPI or card
- Create discount campaigns for regular or repeat customers on selected services, with an email notification to every targeted customer
- Manage facelift kits with ordered photo galleries
- See every customer with their cars, bookings, completed visits, total spent and last visit, and open a customer's full booking history
- Track the business on a dashboard: money received per month, bookings by status, top services, repeat customers and the week ahead

**Visitors**
- Browse active services and facelift kits, filtered by car make and model

## Business rules

**Bookings**
- A booking is for one car, one date and 1 to 10 services.
- Dates can be chosen from tomorrow up to 60 days ahead.
- A car can have only one open booking (pending or accepted) per day.
- Each booked service keeps the price it had at booking time, and the booking keeps its final total, so later price or offer changes never affect existing bookings.
- Customers can reschedule or cancel a booking only while it's pending or accepted, and only before the appointment day. A rescheduled booking returns to pending for the garage to confirm.

**Payments**
- A new booking asks for a deposit of 20% of its total, rounded up to the next ₹100 and paid online. The garage can accept the booking only once the deposit is paid.
- If a booking is rejected or cancelled, its online deposit is refunded automatically.
- Staff record the rest at the studio (cash, UPI or card) for an accepted or completed booking. The server works out the amount (the whole balance still due), so a booking can't be paid twice or for more than its total.
- Revenue is the money actually received and kept, counted by payment date.

**Customers and offers**
- New customers are **regular**. A customer becomes a **repeat** customer after their first completed visit.
- Each offer targets either regular or repeat customers, covers selected services and has an end date.
- When a booking is made, every offer available to the customer is evaluated and the one that **saves the most money** is applied. An offer only reduces the price of the services it covers.

**Catalogue**
- Services, offers and facelift kits are deactivated rather than deleted, so booking history always stays intact.
- Licence plates are stored in a normalised form (`mh 12-ab 1234` → `MH12AB1234`) and must be unique.

## Booking life cycle

```
           accept               complete
PENDING ──────────▶ ACCEPTED ──────────▶ COMPLETED    (the customer becomes a repeat customer)
   │                    │
   │ reject             │ cancel (customer)
   ▼                    ▼
REJECTED            CANCELLED          (a pending booking can also be cancelled)
```

Each action is allowed only from the status shown. Accepting needs the deposit to be paid, and completing is allowed on or after the appointment day.

## Architecture and design

The API follows a layered design: **controllers** (HTTP and validation) → **services** (business rules and transactions) → **repositories** (Spring Data JPA) → MySQL. Requests and responses use immutable DTO records, so entities are never exposed directly.

- **Authentication:** stateless JWT (HS256) using Spring Security's OAuth2 Resource Server support. Passwords are hashed with BCrypt.
- **Authorization:** role-based URL rules (`ADMIN`, `CUSTOMER`) and consistent JSON responses for 401 and 403.
- **Ownership:** customer endpoints live under `/api/customers/me/...`, and the customer id is always taken from the verified token through a `@CurrentUserId` annotation, never from the URL or request body. Requests for another customer's data return 404.
- **Concurrency:** bookings take a pessimistic lock on the car row (`SELECT ... FOR UPDATE`) under `READ COMMITTED` isolation, so two simultaneous requests can't book the same car on the same day. Status changes and payments lock the booking row, so customer and admin actions on the same booking never overwrite each other.
- **Online payments:** Razorpay orders and checkout. The browser never decides that a payment succeeded: the server checks the gateway's HMAC-SHA256 signature (with a constant-time comparison) against the order it created for that booking. Each gateway payment is recorded once (a unique key), and one order is reused per deposit, so a deposit can't be paid twice. The provider sits behind a `PaymentGateway` interface, so the services are tested without network calls.
- **Events:** creating an offer publishes an application event. A listener sends the notifications on a background thread, and only after the transaction commits (`@TransactionalEventListener` + `@Async`), so the admin's request never waits for email delivery. Email goes through an `EmailSender` interface, so the delivery channel can change without touching business code.
- **Query efficiency:** list endpoints load related data with `@EntityGraph`, so each list is fetched in a single query instead of one query per row. The staff statistics are aggregated by the database (`GROUP BY` queries mapped to Spring Data projections), so no endpoint loads every booking to count it.
- **Errors:** every error is an RFC 9457 `ProblemDetail` (`application/problem+json`), with field-level messages for validation failures.
- **Time:** an injected `Clock` set to Asia/Kolkata defines "today" for all date rules, which keeps them consistent on any server and testable.
- **Configuration:** all secrets and connection settings come from environment variables; none are stored in the repository.
- **Schema:** versioned Flyway SQL migrations create and change the tables. Hibernate only validates the entity mappings against them at startup, so every schema change is an explicit, reviewable file.

## Web app

A responsive single-page app with three areas: the public catalogue, the customer area (**My garage**) and the **Staff area**.

| Page | What it does |
|---|---|
| Services, Facelift kits | Public catalogue; kits can be filtered by make and model, and the filter is kept in the address so it can be shared |
| Sign up, Log in | Customer and staff log-in; the session is kept in the browser and cleared when the token expires |
| Book a service | Pick a car, a date and services, with a live price that shows the best offer before booking |
| My garage | Bookings with their status, price and applied offer; reschedule or cancel open bookings |
| My cars, Account | Add, edit and remove cars (with the kits that fit each one); update details and password |
| Staff area | Bookings dashboard with accept, reject and complete; manage services, offers and facelift kits |

- **Data:** each API call is a TanStack Query hook, so lists are cached, refreshed after every change, and always show loading, empty and error states.
- **Routing:** React Router with role-based guards; customers and staff only see their own areas.
- **Forms:** server-side validation messages appear under the matching fields; destructive actions use an inline two-step confirm.
- **Prices:** the booking preview uses the same offer rules and rounding as the API, in integer paise, and the confirmation shows the server's final numbers.
- **Design:** a dark theme built from Tailwind CSS design tokens, usable from phone width up, with keyboard focus styles and accessible labels.

## Deployment

- **One image:** a multi-stage `Dockerfile` builds the React app with Node, builds the Spring Boot jar with the app inside it, and runs it on a Java runtime as a non-root user.
- **One origin:** Spring Boot serves the web app's files and answers any page address with `index.html` (the single-page app fallback), while every `/api/**` path stays protected. The browser and the API share one origin, so no CORS setup is needed.
- **Production profile:** `application-prod.properties` reads the port from `PORT`, turns off SQL logging and compresses responses.
- **Hosting:** the image runs on Render, with a MySQL-compatible TiDB Cloud database reached over TLS. Flyway applies the migrations on start-up, and all secrets are set as environment variables on the host.

## Domain model

| Entity | Description |
|---|---|
| Customer | Name, unique email, mobile, password hash, customer type (regular or repeat) |
| Admin | Garage staff account |
| Car | Make, model, colour, unique licence plate; belongs to a customer |
| GarageService | Catalogue entry with name, description, price and active flag |
| Appointment | A booking: customer, car, date, status, applied discount, final total, deposit, and the amounts paid and refunded |
| AppointmentItem | One booked service with its price at booking time |
| Payment | Money received for a booking: amount, method (cash, UPI, card or online) and date; online payments also keep the gateway's payment and refund ids |
| Discount | Percentage offer for a customer type, valid until a date, covering selected services |
| FaceliftKit | Body or styling kit for a car make and model, with an ordered list of photos |

Money is stored as `DECIMAL(10,2)` and handled as `BigDecimal`. Every table records `created_at` and `updated_at` automatically.

## Tech stack

| Area | Technology |
|---|---|
| Language and framework | Java 17, Spring Boot 4.2 (Spring Web MVC) |
| Data | Spring Data JPA, Hibernate 7, MySQL, Flyway |
| Security | Spring Security, OAuth2 Resource Server (JWT), BCrypt |
| Validation and errors | Jakarta Bean Validation, ProblemDetail (RFC 9457) |
| Payments | Razorpay (Orders API and Checkout), Spring `RestClient` |
| Testing | JUnit 5, Mockito, AssertJ, MockMvc, Spring Security Test |
| Frontend | React 19, TypeScript, Vite, React Router, TanStack Query, Tailwind CSS |
| Build and CI | Maven (wrapper), npm, GitHub Actions (backend tests against a MySQL service container; frontend lint and build) |
| Deployment | Docker (multi-stage build), Render, TiDB Cloud (MySQL-compatible) |

## API overview

| Area | Endpoints | Access |
|---|---|---|
| Auth | `POST /api/auth/customers/register`, `POST /api/auth/customers/login`, `POST /api/auth/admin/login` | Public |
| Services | `GET /api/services` | Public |
| | `GET, POST /api/admin/services`, `PUT /api/admin/services/{id}`, `PATCH /api/admin/services/{id}/active?value=` | Admin |
| Facelift kits | `GET /api/facelift-kits?make=&model=` | Public |
| | `GET /api/customers/me/cars/{carId}/facelift-kits` | Customer |
| | `GET, POST /api/admin/facelift-kits`, `PUT /api/admin/facelift-kits/{id}`, `PATCH /api/admin/facelift-kits/{id}/active?value=` | Admin |
| Profile | `GET, PUT /api/customers/me`, `POST /api/customers/me/password` | Customer |
| Cars | `GET, POST /api/customers/me/cars`, `PUT, DELETE /api/customers/me/cars/{id}` | Customer |
| Bookings | `GET, POST /api/customers/me/appointments`, `GET /api/customers/me/appointments/{id}` | Customer |
| | `POST /api/customers/me/appointments/{id}/reschedule`, `POST /api/customers/me/appointments/{id}/cancel` | Customer |
| | `GET /api/admin/appointments?status=`, `GET /api/admin/appointments/{id}` | Admin |
| | `POST /api/admin/appointments/{id}/accept`, `.../reject`, `.../complete` | Admin |
| Payments | `POST /api/customers/me/appointments/{id}/deposit/order`, `.../deposit/confirm` | Customer |
| | `POST /api/admin/appointments/{id}/payments` | Admin |
| Customers | `GET /api/admin/customers`, `GET /api/admin/customers/{id}` | Admin |
| Stats | `GET /api/admin/stats` | Admin |
| Discounts | `GET /api/customers/me/discounts` | Customer |
| | `GET, POST /api/admin/discounts`, `PUT /api/admin/discounts/{id}`, `PATCH /api/admin/discounts/{id}/active?value=` | Admin |

Authenticated requests send the token as `Authorization: Bearer <token>`. Example validation error:

```json
{
  "title": "Bad Request",
  "status": 400,
  "detail": "Some fields are invalid",
  "errors": {
    "make": "Make is required",
    "licensePlate": "License plate must look like MH12AB1234"
  }
}
```

## Getting started

**Prerequisites:** Java 17, MySQL 8 or newer, and Node.js 22.

**1. Create the database and an application user** (as the MySQL root user):

```sql
CREATE DATABASE cargarage_db;
CREATE USER 'cargarage_app'@'localhost' IDENTIFIED BY 'choose-a-strong-password';
GRANT ALL PRIVILEGES ON cargarage_db.* TO 'cargarage_app'@'localhost';
```

**2. Set the environment variables:**

| Variable | Required | Default | Purpose |
|---|---|---|---|
| `DB_PASSWORD` | Yes | | Password of the database user |
| `JWT_SECRET` | Yes | | Base64 of at least 32 random bytes, used to sign tokens |
| `DB_URL` | No | `jdbc:mysql://localhost:3306/cargarage_db` | JDBC URL |
| `DB_USERNAME` | No | `cargarage_app` | Database user |
| `JWT_EXPIRY_MINUTES` | No | `60` | Token lifetime |
| `ADMIN_EMAIL`, `ADMIN_PASSWORD`, `ADMIN_NAME` | No | | Creates the first admin account on start-up if none exists |
| `RAZORPAY_KEY_ID`, `RAZORPAY_KEY_SECRET` | No | | Razorpay API keys (test or live mode). Without them, online payments are off and bookings ask for no deposit |

Generate a `JWT_SECRET` with either of these:

```bash
openssl rand -base64 32
```

```powershell
$bytes = New-Object byte[] 32; [Security.Cryptography.RandomNumberGenerator]::Create().GetBytes($bytes); [Convert]::ToBase64String($bytes)
```

**3. Start the API:**

```bash
cd backend
./mvnw spring-boot:run        # on Windows: .\mvnw.cmd spring-boot:run
```

The API runs at `http://localhost:8080`. On first start, Flyway creates the tables from the SQL migrations in `src/main/resources/db/migration`.

**4. Start the web app** (in a second terminal):

```bash
cd frontend
npm ci
npm run dev
```

Open `http://localhost:5173`. The development server forwards `/api` requests to the API on port 8080.

**Or run everything as one container**, the same way it's deployed. Point the `DB_*` variables at a MySQL database the container can reach:

```bash
docker build -t cargarage .
docker run -p 8080:8080 -e DB_URL=... -e DB_USERNAME=... -e DB_PASSWORD=... -e JWT_SECRET=... cargarage
```

Then open `http://localhost:8080`.

## Testing

```bash
cd backend
./mvnw test

cd frontend
npm run lint
npm run build    # type-checks with tsc, then builds
```

| Level | What it covers |
|---|---|
| Unit tests (JUnit 5, Mockito) | Discount calculation and best-offer selection; the booking state machine and date rules; deposits, payment signature checks, refunds and studio payments; the dashboard statistics, using a fixed `Clock` |
| Web layer tests (`@WebMvcTest`) | Requests through the real security configuration: 401 without a token, 403 for the wrong role, customer id taken from the token, 400 with field errors, 404 for another customer's car |
| Application test | The full application context starting against MySQL, including the Flyway migrations and Hibernate's schema validation |

The application test needs `DB_PASSWORD` and `JWT_SECRET`. GitHub Actions runs the backend suite on every push against a temporary MySQL 8.4 container, and lints, type-checks and builds the web app.

## Project structure

```
cargarage/
├── backend/                     Spring Boot REST API
│   ├── src/main/java/com/cargarage/backend/
│   │   ├── config/              security, async, clock, web app serving, first-admin setup
│   │   ├── controller/          REST endpoints (public, customer, admin)
│   │   ├── dto/                 request and response records
│   │   ├── entity/              JPA entities and enums
│   │   ├── event/               application events
│   │   ├── exception/           exceptions and the global ProblemDetail handler
│   │   ├── notification/        email sending and event listeners
│   │   ├── repository/          Spring Data repositories
│   │   ├── security/            JWT tokens, roles, @CurrentUserId
│   │   └── service/             business logic
│   └── src/main/resources/
│       ├── db/migration/        Flyway SQL migrations
│       └── application*.properties
├── frontend/                    React web app
│   └── src/
│       ├── api/                 typed API client and TanStack Query hooks
│       ├── auth/                session storage and role guards
│       ├── components/          layout, shared UI and staff forms
│       ├── lib/                 price calculation and formatting
│       └── pages/               one component per screen
├── Dockerfile                   builds the web app and the API into one image
└── .github/workflows/           continuous integration
```

## Roadmap

- Email delivery through an SMTP provider (the notification flow is in place; messages are currently written to the application log)
- Photo uploads for facelift kits (kits currently use photo links)
- End-to-end browser tests for the main booking flows
- Razorpay webhooks, so a payment is recorded even if the customer closes the page before it's confirmed

## Author

**Saurabh Dixit**: [GitHub](https://github.com/saurabhdixit03) · [LinkedIn](https://www.linkedin.com/in/saurabhdixit03)