# Distributed Order and Inventory Management System

A Java and Spring Boot backend for real-time order placement, asynchronous inventory reservation, and stock visibility using PostgreSQL, Redis cache, and Redis Streams.

The project is designed as a portfolio-ready backend system: it demonstrates REST APIs, database-backed state transitions, async event processing, retry handling, Dockerized infrastructure, and testable service-layer logic.

## Features

- Place orders and track status as `PENDING`, `PLACED`, `FAILED`, or `CANCELLED`.
- Reserve inventory asynchronously through Redis Streams.
- Prevent overselling with conditional PostgreSQL stock updates.
- Cache product stock in Redis for faster reads.
- Retry failed inventory events before marking pending orders as failed.
- Cancel pending or placed orders and release stock when needed.
- View inventory, order totals, and recent orders from a simple dashboard.
- Manage database schema and seed data with Flyway migrations.
- Run tests automatically with a GitHub Actions CI workflow.
- Run the full stack with Docker Compose.

## Tech Stack

| Layer | Technology |
| --- | --- |
| Language | Java 17 |
| Framework | Spring Boot 3 |
| API | Spring Web REST controllers |
| Database | PostgreSQL 16 |
| Persistence | Spring Data JPA, Hibernate |
| Migrations | Flyway |
| Cache | Redis |
| Queue | Redis Streams |
| Build | Maven |
| Containers | Docker, Docker Compose |
| CI | GitHub Actions |
| Tests | JUnit 5, Mockito |

## Architecture

```text
Client or Dashboard
   |
   v
Order API
   |
   v
OrderService saves PENDING order
   |
   v
Redis Streams publishes inventory reservation event
   |
   v
Inventory worker reserves stock in PostgreSQL
   |
   v
Order becomes PLACED or FAILED, Redis stock cache is refreshed
```

PostgreSQL is the source of truth for product stock. Redis improves read performance and Redis Streams decouples order creation from inventory reservation.

Detailed architecture notes are in [docs/ARCHITECTURE.md](docs/ARCHITECTURE.md).

## Project Structure

```text
.
+-- docs/                         # API, architecture, and structure notes
+-- src/main/java/com/doims/
|   +-- config/                   # Configuration properties
|   +-- controller/               # REST controllers and error handling
|   +-- dto/                      # Request and response DTOs
|   +-- entity/                   # JPA entities and enums
|   +-- event/                    # Redis Streams publisher and consumer
|   +-- exception/                # Business exceptions
|   +-- repository/               # Spring Data JPA repositories
|   +-- service/                  # Core business logic
+-- src/main/resources/
|   +-- application.yml           # Spring configuration
|   +-- db/migration/             # Flyway schema and seed migrations
|   +-- static/index.html         # Dashboard UI
+-- src/test/java/com/doims/      # Unit tests
+-- .github/workflows/ci.yml      # GitHub Actions test workflow
+-- Dockerfile                    # App container build
+-- docker-compose.yml            # App, PostgreSQL, Redis
+-- .env.example                  # Optional local environment overrides
+-- mvnw                          # Maven helper script
+-- pom.xml                       # Maven project configuration
```

More details are in [docs/PROJECT_STRUCTURE.md](docs/PROJECT_STRUCTURE.md).

## Quick Start

Prerequisite: Docker Desktop should be running.

Start the full stack:

```bash
docker compose up --build -d
```

Open the dashboard:

```text
http://localhost:8081
```

Check container status:

```bash
docker compose ps
```

Stop the stack:

```bash
docker compose down
```

Reset local database and Redis data:

```bash
docker compose down -v
```

The app uses port `8081` by default so it does not conflict with Jenkins on `8080`.

## Local Development

Start only PostgreSQL and Redis:

```bash
docker compose up -d postgres redis
```

Run the Spring Boot app:

```bash
./mvnw spring-boot:run
```

Run tests:

```bash
./mvnw test
```

The `mvnw` script uses local Maven when available. If Maven is not installed, it runs Maven through Docker.

## Configuration

Docker Compose uses sensible defaults. To override them, copy `.env.example` to `.env` and edit the values.

| Variable | Default | Description |
| --- | --- | --- |
| `APP_PORT` | `8081` | Host port mapped to the application container. |
| `SERVER_PORT` | `8081` | Spring Boot server port inside the app container. |
| `POSTGRES_DB` | `doims` | PostgreSQL database name. |
| `POSTGRES_USER` | `doims` | PostgreSQL username. |
| `POSTGRES_PASSWORD` | `doims` | PostgreSQL password. |
| `POSTGRES_PORT` | `5432` | Host port mapped to PostgreSQL. |
| `REDIS_PORT` | `6379` | Host port mapped to Redis. |

Application-level settings are defined in [src/main/resources/application.yml](src/main/resources/application.yml).

## Database Migrations

Schema creation and demo seed data are managed with Flyway:

```text
src/main/resources/db/migration/
+-- V1__create_order_inventory_schema.sql
+-- V2__seed_demo_products.sql
```

Hibernate runs with `ddl-auto: validate`, so the application checks that JPA entities match the database schema instead of silently changing tables at startup.

## API Examples

Create a product:

```bash
curl -X POST http://localhost:8081/api/products \
  -H 'Content-Type: application/json' \
  -d '{"sku":"HEADSET-PRO","name":"Headset Pro","stock":15}'
```

Place an order:

```bash
curl -X POST http://localhost:8081/api/orders \
  -H 'Content-Type: application/json' \
  -d '{"customerId":"customer-1001","productId":1,"quantity":2}'
```

Read dashboard data:

```bash
curl http://localhost:8081/api/dashboard
```

Full endpoint documentation is in [docs/API.md](docs/API.md).

## Seed Data

The local database starts with these products through `V2__seed_demo_products.sql`:

| SKU | Name | Stock |
| --- | --- | --- |
| `LAPTOP-PRO-14` | Laptop Pro 14 | `12` |
| `WIRELESS-MOUSE` | Wireless Mouse | `50` |
| `USB-C-DOCK` | USB-C Dock | `20` |

## Testing

Run the unit test suite:

```bash
./mvnw test
```

Current test coverage focuses on:

- Successful inventory reservation.
- Insufficient stock handling.
- Skipping already processed orders.
- Publishing inventory events when orders are placed.
- Fast failure when requested quantity exceeds visible stock.

The same test command runs in GitHub Actions on pushes to `main` and on pull requests.

## Design Notes

- Orders are accepted quickly and processed asynchronously.
- Redis cache is advisory; PostgreSQL remains the source of truth.
- Inventory reservation uses atomic conditional updates to avoid overselling.
- Flyway owns schema changes; Hibernate validates mappings at startup.
- Redis Streams gives the project a queue-based workflow without needing Kafka for the first version.
- Docker Compose makes the system easy to run locally for demos and portfolio review.

## Future Improvements

- Add integration tests with Testcontainers.
- Add OpenAPI/Swagger documentation.
- Add authentication and customer accounts.
- Add Kafka as an alternative event broker.
- Add metrics with Spring Boot Actuator and Prometheus.
- Add optimistic locking or audit history for inventory changes.
