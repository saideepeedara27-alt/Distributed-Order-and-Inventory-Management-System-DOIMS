# API Reference

Base URL for the Docker setup:

```text
http://localhost:8081
```

Orders are accepted asynchronously. A newly created order can return as `PENDING`, then the Redis Streams worker reserves inventory and updates the order to `PLACED` or `FAILED`.

## Products

| Method | Path | Description |
| --- | --- | --- |
| `GET` | `/api/products` | List products and current database stock. |
| `POST` | `/api/products` | Create a product. |
| `GET` | `/api/products/{productId}/stock` | Read database stock and cached stock for one product. |
| `PATCH` | `/api/products/{productId}/stock` | Increase or decrease product stock. |

Create a product:

```bash
curl -X POST http://localhost:8081/api/products \
  -H 'Content-Type: application/json' \
  -d '{"sku":"HEADSET-PRO","name":"Headset Pro","stock":15}'
```

Adjust stock:

```bash
curl -X PATCH http://localhost:8081/api/products/1/stock \
  -H 'Content-Type: application/json' \
  -d '{"delta":5}'
```

## Orders

| Method | Path | Description |
| --- | --- | --- |
| `POST` | `/api/orders` | Create an order and publish an inventory reservation event. |
| `GET` | `/api/orders` | List recent orders. |
| `GET` | `/api/orders/{orderId}` | Read one order. |
| `POST` | `/api/orders/{orderId}/cancel` | Cancel a pending or placed order. |

Place an order:

```bash
curl -X POST http://localhost:8081/api/orders \
  -H 'Content-Type: application/json' \
  -d '{"customerId":"customer-1001","productId":1,"quantity":2}'
```

Cancel an order:

```bash
curl -X POST http://localhost:8081/api/orders/{orderId}/cancel
```

## Dashboard

| Method | Path | Description |
| --- | --- | --- |
| `GET` | `/api/dashboard` | Returns order totals, inventory, and recent orders for the dashboard. |

Read dashboard data:

```bash
curl http://localhost:8081/api/dashboard
```

## Error Format

Validation and business-rule errors use a consistent response shape:

```json
{
  "timestamp": "2026-06-08T13:14:08.987609674Z",
  "status": 400,
  "error": "Validation failed",
  "details": [
    "customerId must not be blank"
  ]
}
```
