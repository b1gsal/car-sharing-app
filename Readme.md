# Car sharing service backend API

This is a backend API for a car sharing service that covers full car rental life cycle from fleet inventory management and user authentication to processing Stripe payments and sending Telegram notifications.

## Technologies and Tools:
- **Language and Core:** Java 17, Spring Boot, Maven
- **Security:** Spring Security, JWT
- **Database:** Spring Data JPA, Liquibase, MySQL, Hibernate
- **Containerization:** Docker, Docker Compose
- **Code Generation:** MapStruct, Lombok
- **External Integrations:** Stripe API (`stripe-java`), Telegram Bot API
- **Testing:** Testcontainers, JUnit 5, Mockito, MockMvc
- **Documentation:** Swagger / OpenAPI (`springdoc-openapi`)

## Database Model Diagram
```mermaid
erDiagram
    users ||--o{ users_roles : has
    roles ||--o{ users_roles : assigned_to
    users ||--o{ rentals : makes
    cars ||--o{ rentals : reserved_in
    rentals ||--o{ payments : has

    users {
        bigint id PK
        varchar email UK
        varchar password
        varchar first_name
        varchar last_name
        bit is_deleted
    }
    roles {
        bigint id PK
        varchar name UK
    }
    cars {
        bigint id PK
        varchar brand
        varchar model
        int inventory
        varchar type
        decimal daily_fee
        varchar image_file
        bit is_deleted
    }
    rentals {
        bigint id PK
        date rental_date
        date return_date
        date actual_return_date
        bigint car_id FK
        bigint user_id FK
    }
    payments {
        bigint id PK
        varchar status
        varchar type
        bigint rental_id FK
        varchar session_url
        varchar session_id
        decimal amount_to_pay
        datetime created_at
    }
```

## Features and API Endpoints

### 1. [AuthenticationController.java](src/main/java/com/github/b1gsal/carsharingservice/controller/AuthenticationController.java)
Registration for new users and authentication using JWT tokens.

### 2. [UserController.java](src/main/java/com/github/b1gsal/carsharingservice/controller/UserController.java)
Manage authenticated user profile info (`/users/me`) and update user roles by administration (`ROLE_MANAGER`).

### 3. [CarController.java](src/main/java/com/github/b1gsal/carsharingservice/controller/CarController.java)
CRUD operations for car inventory. Public access for viewing available vehicles, full management (create, update, soft delete) reserved for managers.

### 4. [RentalController.java](src/main/java/com/github/b1gsal/carsharingservice/controller/RentalController.java)
Create car rentals (automatically decrements inventory), return rented cars (increments inventory and sets actual return date), and search rentals filtered by user ID and active status.

### 5. [PaymentController.java](src/main/java/com/github/b1gsal/carsharingservice/controller/PaymentController.java)
Stripe payment checkout session creation, payment verification (`success`/`cancel` endpoints), penalty fee calculation for overdue rentals (`FINE_MULTIPLIER`), and payment session renewal for expired payments.

### 6. Notification & Scheduler Services
- **[TelegramNotificationServiceImpl.java](src/main/java/com/github/b1gsal/carsharingservice/service/notification/TelegramNotificationServiceImpl.java)** — Real-time notification messages sent to Telegram chat on new rentals and successful payments.
- **[OverdueRentalScheduler.java](src/main/java/com/github/b1gsal/carsharingservice/scheduler/OverdueRentalScheduler.java)** — Scheduled daily check for unreturned overdue cars with Telegram alert broadcast.
- **[ExpiredPaymentScheduler.java](src/main/java/com/github/b1gsal/carsharingservice/scheduler/ExpiredPaymentScheduler.java)** — Scheduled periodic check for expired Stripe sessions to mark them as `EXPIRED`.

## Frontend
A web client for this API lives in a separate repository: **[b1gsal/car-sharing-frontend](https://github.com/b1gsal/car-sharing-frontend)** (Angular, Tailwind CSS). It covers the catalog, car pages with booking and Stripe checkout, the customer account and a manager panel. See its README for screenshots and how to run both together.

The original backend-only version is tagged [`v1.0`](https://github.com/b1gsal/car-sharing-app/tree/v1.0). These backend changes were made for the frontend:
- **CORS:** browser calls are allowed from the origins in `CORS_ALLOWED_ORIGINS` (default `http://localhost:4200`). Anonymous calls to protected endpoints now get `401` instead of `403`.
- **Roles in the JWT:** tokens carry a `roles` claim (for example `["ROLE_MANAGER"]`), so the client can show manager tools without an extra request. The signing key comes from `JWT_SECRET` and the token lifetime from `JWT_EXPIRATION_MS` (24 hours by default).
- **Car images:** managers upload a JPEG, PNG or WebP image (up to 5 MB, type checked from the file content) with `POST /cars/{id}/image` and remove it with `DELETE /cars/{id}/image`. Images are served publicly from `GET /images/{file}` with long-lived caching, and `CarResponseDto` includes `imageUrl`. Files are stored on disk behind an `ImageStorage` interface (a named Docker volume in Compose), so another storage such as S3 can be added later.
- **Deleting a rented car:** `DELETE /cars/{id}` returns `409 Conflict` with a clear message while the car has an active rental.
- **Idempotent payments:** opening the Stripe success link again returns the already-paid payment instead of failing. Stripe now redirects back to the frontend (`PAYMENT_DOMAIN_URL`).
- **Fixes and demo data:** rentals of deleted cars and users stay in listings, role updates for unknown users return `404`, and a Liquibase `demo` context seeds eight cars and two demo accounts. Docker Compose turns the `demo` context on; other runs use `LIQUIBASE_CONTEXTS=default` unless you set it.
- **Seeded manager disabled:** the `manager@gmail.com` account from the original migrations had a password hash that is public in this repository. A new changeset disables it in every environment and keeps its rentals and payments.

## Getting started

### Requirements
- Git
- JDK 17 or higher
- Docker Desktop
- Maven 3.8+

### 1. Clone the repository
```bash
git clone https://github.com/b1gsal/car-sharing-app.git
cd car-sharing-app
```

### 2. Environment Configuration
Create `.env` file from `.env.sample`:
```bash
cp .env.sample .env
```

Fill in environment variables in `.env`:
```env
MYSQLDB_USER=root
MYSQLDB_PASSWORD=root
MYSQLDB_DATABASE=car_sharing
MYSQLDB_LOCAL_PORT=3307
MYSQLDB_DOCKER_PORT=3306
MYSQLDB_ROOT_PASSWORD=root

STRIPE_SECRET_KEY=your_stripe_secret_key_here
TELEGRAM_BOT_TOKEN=your_telegram_bot_token_here
TELEGRAM_CHAT_ID=your_telegram_chat_id_here

# Required: HMAC key for signing JWTs, at least 64 bytes. Generate with: openssl rand -hex 64
JWT_SECRET=your_jwt_secret_here
JWT_EXPIRATION_MS=86400000
PAYMENT_DOMAIN_URL=http://localhost:4200
CORS_ALLOWED_ORIGINS=http://localhost:4200
```
The application doesn't start without `JWT_SECRET`.

### 3. Build the project
Compile the application and package it:
```bash
./mvnw clean package -DskipTests
```

### 4. Run the application

#### Option A: Run with Docker (Multi-container)
Builds application image and runs both MySQL and Spring Boot in Docker containers:
```bash
docker-compose up --build
```
- **Demo accounts** (created by the `demo` context): manager `demo.manager@example.com` / `manager123`, customer `demo.customer@example.com` / `customer123`. Stripe test card: `4242 4242 4242 4242` with any future date and any CVC.
- **Application URL:** `http://localhost:8080`
- **Swagger Documentation:** `http://localhost:8080/swagger-ui/index.html`
- **Health Check:** `http://localhost:8080/actuator/health`

#### Option B: Run with IDE (Local Development)
1. Run MySQL in Docker:
```bash
docker-compose up -d mysql
```
2. Launch [CarSharingServiceApplication.java](src/main/java/com/github/b1gsal/carsharingservice/CarSharingServiceApplication.java) directly from IntelliJ IDEA or run:
```bash
LIQUIBASE_CONTEXTS=demo ./mvnw spring-boot:run
```
Leave out `LIQUIBASE_CONTEXTS=demo` to start without the demo cars and accounts.
- **Application URL:** `http://localhost:8080`
- **Swagger Documentation:** `http://localhost:8080/swagger-ui/index.html`

## Swagger Documentation
Interactive OpenAPI documentation is available while the application is running:
- `http://localhost:8080/swagger-ui/index.html`

## Challenges and Solutions
- **Stateless Security & Role Authorization:** Implemented stateless JWT authentication integrated with Spring Security to strictly enforce access rights between customers (`ROLE_CUSTOMER`) and administrators (`ROLE_MANAGER`).
- **Overdue Penalties & Payment Renewal:** Implemented automated fine calculation for late returns (`FINE_MULTIPLIER = 2`) and added an automated session tracking mechanism that allows users to renew expired Stripe checkout sessions.
- **Automated Notifications & Schedulers:** Created a dedicated Telegram notification service with `@Scheduled` cron tasks for daily overdue rental alerts and automated status synchronization for expired payments.
- **Integration Testing:** Utilized Testcontainers with a real MySQL Docker instance to ensure end-to-end reliability for all controllers and service layers.