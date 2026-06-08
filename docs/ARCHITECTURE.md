# Architecture

This project models a simplified real-time order and inventory service similar to a backend workflow used in commerce systems.

## Component Flow

```text
Client or Dashboard
   |
   v
REST Controllers
   |
   v
OrderService
   |
   | 1. Validate product and visible stock
   | 2. Save order as PENDING
   | 3. Publish RESERVE_STOCK event
   v
Redis Streams: inventory.events
   |
   v
InventoryEventConsumer
   |
   | 4. Reserve stock with a conditional database update
   | 5. Mark order PLACED or FAILED
   | 6. Refresh Redis stock cache
   v
PostgreSQL + Redis Cache
```

## Main Responsibilities

| Package | Responsibility |
| --- | --- |
| `controller` | REST endpoints and request routing. |
| `service` | Business logic for orders, products, inventory, and cache handling. |
| `event` | Redis Streams producer and consumer. |
| `repository` | Spring Data JPA database access. |
| `entity` | PostgreSQL-backed domain entities. |
| `dto` | Request and response objects. |
| `config` | Application configuration properties. |
| `exception` | Business exceptions mapped by the global exception handler. |

## Schema Management

Database schema changes are managed with Flyway migrations under `src/main/resources/db/migration`.

| Migration | Purpose |
| --- | --- |
| `V1__create_order_inventory_schema.sql` | Creates products, customer orders, constraints, and indexes. |
| `V2__seed_demo_products.sql` | Inserts idempotent starter products for local demos. |

Hibernate is configured with `ddl-auto: validate`, which means the app verifies entity mappings against the schema at startup instead of creating or mutating tables automatically.

## Order State Model

```text
PENDING -> PLACED
PENDING -> FAILED
PENDING -> CANCELLED
PLACED  -> CANCELLED
```

`PENDING` means the order has been accepted but inventory has not finished processing. `PLACED` means inventory was reserved. `FAILED` means the order could not be fulfilled, usually because stock was insufficient. `CANCELLED` means the user cancelled the order.

## Inventory Safety

PostgreSQL is the source of truth for stock. Redis is used as a fast cache, but final inventory reservation happens through an atomic conditional update:

```sql
update products
   set stock = stock - ?
 where id = ?
   and stock >= ?
```

This prevents overselling when multiple orders arrive at the same time.

## Async Processing

Orders publish reservation events into Redis Streams. The inventory consumer reads from a consumer group, processes events, acknowledges successful reads, and retries failed inventory updates before marking an order as failed.

Default stream settings:

| Setting | Value |
| --- | --- |
| Stream key | `inventory.events` |
| Consumer group | `inventory-service` |
| Max retries | `3` |
| Retry delay | `500ms` |

## Data Stores

| Store | Used For |
| --- | --- |
| PostgreSQL | Products, orders, order status, and source-of-truth stock. |
| Redis Strings | Cached stock values with TTL. |
| Redis Streams | Async inventory reservation events. |
