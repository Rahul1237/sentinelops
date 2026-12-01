# API specification

Commerce write APIs are implemented on the four commerce services. The gateway forwards `/api/orders`, `/api/payments`, `/api/inventory`, and `/api/notifications` to them. OpenAPI documents are not generated yet.

## Gateway

Base URL on a workstation: `http://localhost:8080`

| Method | Path | Downstream |
| --- | --- | --- |
| * | `/api/orders/**` | `http://localhost:8081` |
| * | `/api/payments/**` | `http://localhost:8082` |
| * | `/api/inventory/**` | `http://localhost:8083` |
| * | `/api/notifications/**` | `http://localhost:8084` |

Connect timeout is 500 ms. Response timeout is 3 s. Override a downstream with `ORDER_SERVICE_URL`, `PAYMENT_SERVICE_URL`, `INVENTORY_SERVICE_URL`, or `NOTIFICATION_SERVICE_URL`.

## Every Java service

| Method | Path | Auth |
| --- | --- | --- |
| GET | `/actuator/health` | Public |
| GET | `/actuator/health/liveness` | Public |
| GET | `/actuator/health/readiness` | Public |
| GET | `/actuator/info` | Public |

Outside the `local` and `test` profiles, any other path returns `401` with no body. The local profile permits all routes and is refused when `SENTINELOPS_ENV=prod`.

`/actuator/health` returns `{"status":"UP"}` or `{"status":"DOWN"}`. Component names are included only in the local profile.

Requests and responses use `X-Correlation-Id`. A missing or unsafe value is replaced. The response header is the value that was kept.

Info contains `service`, `boundedContext`, and `environment`.

## AI engine

Base URL, once started: `http://localhost:8091`

| Method | Path | Response |
| --- | --- | --- |
| GET | `/health` | `{"status":"ok","service":"ai-engine"}` |

There is no analysis route yet. When it is added, the response will carry evidence references and an action id from the recovery registry. It will not carry a command to execute.

## Commerce

The order service calls inventory at `sentinelops.commerce.inventory-base-url` and payment at `sentinelops.commerce.payment-base-url`. Local and test default those to `http://localhost:8083` and `http://localhost:8082`. The `prod` profile requires `INVENTORY_SERVICE_URL` and `PAYMENT_SERVICE_URL` and has no localhost fallback. Connect timeout is 500 ms. Response timeout is 3 s.

`Idempotency-Key` is required on the write calls below. It must match `[A-Za-z0-9-]{8,80}`.

### Orders

`POST /api/orders`

```json
{"customerId":"cust-1","currency":"USD","lines":[{"sku":"WIDGET-1","quantity":2,"unitAmount":"5.00"}]}
```

At most 20 lines. Quantity is 1 to 1000. `unitAmount` has at most two fraction digits. A sku may appear once.

| First outcome | HTTP | Order status |
| --- | --- | --- |
| Stock held and charge approved | 201 | `COMPLETED` |
| Same key and same body, already terminal | 200 | stored status |
| Not enough stock | 409 | `FAILED`, code `INSUFFICIENT_STOCK` |
| Charge declined and reservation released | 402 | `COMPENSATED` |
| Inventory or payment cannot be reached, or the release after a decline fails | 503 | `FAILED` |
| Same key, different body | 409 | unchanged, error code `idempotency_conflict` |

The response body is the order: `id`, `customerId`, `status`, `totalAmount`, `currency`, `reservationId`, `paymentId`, `failureCode`, `failureReason`, `lines`, `replayed`.

### Payments

`POST /api/payments` with `orderId`, `amount`, and `currency`. A new approval is `201` and includes `providerReference` starting with `sim-`. A new request with header `X-Force-Decline: true` is stored as `DECLINED` and returns `402`. Replaying either result with the same key returns `200` and ignores a later decline header.

### Inventory

`POST /api/inventory/reservations` with `orderId` and `lines` of `sku` and `quantity`. The first hold is `201`. The same order id is `200` and does not move stock again. Unknown sku and insufficient available stock are both `409` with code `insufficient_stock`.

`POST /api/inventory/reservations/{orderId}/release` returns `204`. A second release is also `204`. A missing reservation is `404` with code `reservation_not_found`.

`GET /api/inventory/stock/{sku}` returns `sku`, `available`, and `reserved`.

Seeded stock is `WIDGET-1` = 100 available and `WIDGET-2` = 50 available.

### Notifications

`POST /api/notifications/dispatches` with `orderId` and `channel` (`EMAIL`) records status `RECORDED`. The first call is `201`. The same key is `200`. `GET /api/notifications/dispatches?orderId=` lists those rows. The order saga does not call this API.

## Error body

Write APIs use `ApiError` from `sentinel-common`:

| Field | Meaning |
| --- | --- |
| code | Stable machine code, for example `validation_failed` |
| message | Human-readable summary |
| correlationId | The id echoed on the response |
| timestamp | UTC instant |
| violations | Field and message pairs. Empty when the error is not a validation failure. |

## Ports

| Process | Port |
| --- | --- |
| api-gateway | 8080 |
| order-service | 8081 |
| payment-service | 8082 |
| inventory-service | 8083 |
| notification-service | 8084 |
| monitoring-service | 8085 |
| telemetry-service | 8086 |
| incident-service | 8087 |
| recovery-service | 8088 |
| oncall-service | 8090 |
| ai-engine | 8091 |
| PostgreSQL | 5432 |
| Redis | 6379 |
| Kafka, host listener | 9092 |
