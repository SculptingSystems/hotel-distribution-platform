# Hotel Distribution Platform

[![CI](https://github.com/SculptingSystems/hotel-distribution-platform/actions/workflows/ci.yml/badge.svg)](https://github.com/SculptingSystems/hotel-distribution-platform/actions)
![Java](https://img.shields.io/badge/Java-21-blue?logo=openjdk&logoColor=white)
![Spring Boot](https://img.shields.io/badge/Spring%20Boot-3.3-brightgreen?logo=springboot&logoColor=white)
![PostgreSQL](https://img.shields.io/badge/PostgreSQL-16-blue?logo=postgresql&logoColor=white)
![License](https://img.shields.io/badge/License-MIT-yellow)

A production-grade B2B hotel distribution backend connecting hotel suppliers with travel buyers. Clean-room implementation of the core domains found in platforms like Hotel Trader. Not a tutorial, not a toy.

## Why this exists

Most portfolio projects demonstrate CRUD. This one demonstrates the problems that actually make hotel distribution hard: two buyers racing for the last room, a supplier pushing nightly rate updates that must be idempotent, a buyer who can only book rate plans they have an active contract for, and webhooks that must survive a process crash.

The domain problems drive the technical decisions. The code exists to solve them.

## Domain model

```
Partner (SUPPLIER | BUYER)
  │
  ├─ Property (hotel)          ← soft-deletable, @SQLRestriction
  │    └─ RoomType             (room category, e.g. "Deluxe King")
  │         └─ RatePlan        (pricing + cancellation policy)
  │              └─ Inventory  (available rooms + rate per night, upsert by date)
  │
  ├─ Contract                  (grants BUYER access to SUPPLIER's rate plans)
  │
  └─ Booking                   (CREATED → CONFIRMED → CANCELLED | COMPLETED)
       └─ WebhookOutbox        (event delivery queue with exponential-backoff retry)
```

## Technical highlights

**Pessimistic locking for bookings.** Two buyers hitting the same rate plan simultaneously acquire a `SELECT FOR UPDATE` lock on the inventory rows. One transaction waits, sees the decremented count, and gets a 409. No retry thundering herd, no lost updates. The lock duration is short (one transaction covers read, validate, decrement, and insert) so throughput impact is negligible at realistic concurrency.

Webhooks use the **Transactional Outbox pattern** rather than `@Async`. A webhook fired asynchronously is lost if the process crashes mid-flight. Writing an outbox row in the same transaction as the booking guarantees the event exists before delivery is attempted. A scheduler picks it up with exponential backoff (1 min, 2 min, 4 min, up to 10 attempts) without needing a message broker.

**Contract-gated bookings.** A buyer can search any publicly available inventory, but can only complete a booking if their partner account holds an active contract with that supplier. The check happens in `BookingService` using the `PartnerPrincipal` from the `SecurityContext`, with no extra database call for the caller's identity.

Partners and properties are never hard-deleted. `@SQLRestriction("deleted_at IS NULL")` on the entity makes the filter transparent to every JPA query including joins, so nothing in the service layer changes. Soft delete is purely a persistence concern. The delete endpoint validates that no active bookings or contracts exist before proceeding.

**Schema versioned with Flyway.** Twelve migrations, never `ddl-auto=create`. With `ddl-auto: validate`, if Hibernate's understanding of the schema disagrees with what Flyway applied, the app refuses to start. This caught a `SMALLINT` vs `INTEGER` mismatch on the first run rather than in production.

## Stack

Java 21 · Spring Boot 3.3 · PostgreSQL 16 · Flyway 10 · Spring Security + JWT · Micrometer/Prometheus · Docker (multi-stage build) · GitHub Actions CI

Spring Data JPA repositories throughout, with `@EntityGraph` on the booking list endpoint to avoid N+1 queries, `@SQLRestriction` on soft-deleted entities, and pessimistic write locks in `InventoryRepository` and `WebhookOutboxRepository`.

## Quick start

Docker Desktop must be running.

```bash
git clone https://github.com/SculptingSystems/hotel-distribution-platform.git
cd hotel-distribution-platform
cp .env.example .env
docker compose up
```

First run builds the image and pulls dependencies (~2 min). Verify with:

```bash
curl http://localhost:8080/actuator/health
```

**Explore the API:** open `http://localhost:8080/swagger-ui.html` in your browser. Every endpoint is listed with full request/response schemas. To call authenticated endpoints, click **Authorize** at the top right, paste your JWT from `POST /auth/login`, and all subsequent requests include it automatically. No Postman or curl needed.

The full supplier-to-buyer flow as executable HTTP requests is also available in [`docs/api-examples.http`](docs/api-examples.http) (IntelliJ / VS Code REST Client). Sample JSON responses for every endpoint are in [`docs/sample-output.md`](docs/sample-output.md).

## API overview

Public endpoints (no token required):

```
POST /partners          Register a supplier or buyer account
POST /auth/login        Authenticate, returns JWT
GET  /inventory/search  Find available rooms by city and dates
GET  /actuator/health   Health check
GET  /actuator/prometheus  Prometheus metrics
GET  /swagger-ui.html   Interactive API docs
```

Supplier endpoints (Bearer token, SUPPLIER role):

```
POST /properties
PUT  /properties/{id}/activate
POST /properties/{id}/room-types
POST /room-types/{id}/rate-plans
PUT  /rate-plans/{id}/inventory   (upsert, idempotent, safe to retry)
POST /contracts
PUT  /contracts/{id}/activate
PUT  /contracts/{id}/terminate
```

Buyer endpoints (Bearer token, BUYER role):

```
POST /bookings
PUT  /bookings/{id}/confirm
PUT  /bookings/{id}/cancel
GET  /bookings           (paginated booking history)
```

Paginated endpoints accept `?page=0&size=20&sort=createdAt,desc`.

## Running tests

Docker must be running. Tests hit a real PostgreSQL database, not H2.

```bash
mvn test
```

```
Tests run: 16, Failures: 0, Errors: 0, Skipped: 0
BUILD SUCCESS
```

CI runs the same suite on every push using a GitHub Actions PostgreSQL service container. A JaCoCo coverage report is generated and uploaded as a build artifact on every run (Actions → latest run → Artifacts).

## Development setup

Requires Java 21 and Maven 3.9+.

```bash
docker compose up -d db    # start only the database
mvn spring-boot:run        # run the app locally
```

Environment variables for Docker deployment are documented in `.env.example`. In local development, `application.yml` values are used directly.

## Deployment

```bash
docker compose up
```

The Docker image uses a multi-stage build. Maven compiles in stage 1, and only the JRE and JAR land in the final image (~200 MB). The process runs as a non-root user.

For production, pass secrets as environment variables:

```bash
JWT_SECRET=<your-secret> DB_PASSWORD=<your-password> docker compose up
```

## Known scope

| Gap | Production approach |
|---|---|
| Webhook retry cap at 10 attempts | Dead-letter queue (SQS, RabbitMQ) |
| No distributed tracing | OpenTelemetry agent |
| No rate limiting | API gateway or Resilience4j |
| Single currency (numeric, no ISO code) | Add `currency_code VARCHAR(3)` to RatePlan |
| Soft delete not cascaded below Property | Extend to RoomType, RatePlan |

## Contributing

See [CONTRIBUTING.md](CONTRIBUTING.md) for dev setup, branching conventions, and PR requirements. To report a security vulnerability privately, see [SECURITY.md](SECURITY.md). This project follows the [Contributor Covenant](CODE_OF_CONDUCT.md) code of conduct.

## License

MIT. See [LICENSE](LICENSE).
