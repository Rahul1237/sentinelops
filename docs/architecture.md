# SentinelOps architecture

SentinelOps watches a distributed application, decides that something is wrong, explains the likely cause with evidence, and runs only recovery actions that a human or a policy has already allowed.

Phase 1 establishes boundaries, contracts, and a local infrastructure stack. Phase 2 adds the commerce saga on top of that stack. The platform still does not detect incidents, call a model, or restart anything.

## Two planes

The commerce services exist so the platform has a real system to watch. They are not the product.

| Plane | Services | Owns |
| --- | --- | --- |
| System under observation | API Gateway, Order, Payment, Inventory, Notification | Orders and the synchronous saga that reserves stock and takes payment |
| Control plane | Monitoring, Telemetry, Incident, Recovery, On-call, AI Engine | Signals, incidents, explanations, approved recovery, paging |

A commerce database is never queried by a control-plane service. A control-plane service learns about commerce only through HTTP, health checks, and Kafka.

## Deployable services

| Service | Runtime | Port | Schema | Responsibility |
| --- | --- | --- | --- | --- |
| api-gateway | Java, Spring Cloud Gateway | 8080 | none | Routes `/api/orders`, `/api/payments`, `/api/inventory`, `/api/notifications`. Timeouts are 500 ms to connect and 3 s to respond. |
| order-service | Java | 8081 | `orders` | Order aggregate. Later it calls inventory and payment and publishes `order-events`. |
| payment-service | Java | 8082 | `payments` | Payment attempts. Does not own orders. |
| inventory-service | Java | 8083 | `inventory` | Stock and reservations. |
| notification-service | Java | 8084 | `notifications` | Commerce notifications. Consumes `order-events` only. |
| monitoring-service | Java | 8085 | `monitoring` | Thresholds and active probes. The only publisher of `incident-signals`. |
| telemetry-service | Java | 8086 | `telemetry` | Validates and stores logs, metrics rollups, and traces for query. Does not open incidents. |
| incident-service | Java | 8087 | `incidents` | Incident lifecycle, audit, and the dependency graph. |
| recovery-service | Java | 8088 | `recovery` | Allowlisted actions, approval, execution, verification, rollback. |
| oncall-service | Java | 8090 | `oncall` | Schedules and escalation. Consumes incident lifecycle events. |
| ai-engine | Python, FastAPI | 8091 | none | Stateless analysis. Phase 1 serves `/health` only. |

## Decisions that constrain later phases

### The dependency graph stays inside incident-service

Blast radius is calculated while an incident is opened. A separate graph process would add a network hop on that path and another operational surface. The package `com.sentinelops.incident.graph` must not depend on incident lifecycle types, so it can move later if a profile shows CPU contention.

PostgreSQL stores directed edges. Traversal is an in-memory walk over a catalog that will be tens or hundreds of nodes, not millions. A graph database is not justified until a query we actually run cannot be served by that model.

### Detection does not read the telemetry database

`monitoring-service` and `telemetry-service` are two consumer groups on the same metric and health topics. Detection stays up when storage is slow or down. The cost is reading each event twice, which is what consumer groups are for. Only monitoring may publish `incident-signals`.

### Signals and lifecycle events are different topics

`incident-signals` carries detections. `incident-events` carries `incident.opened`, `incident.acknowledged`, and `incident.resolved`. One topic for both would make incident-service consume its own writes.

### Order notifications are not logs

`order-events` is a commerce topic. `application-logs` is observability. The notification service does not parse logs to decide that an order was placed.

### PostgreSQL is one local instance and nine owners

Each service has its own role and schema. Roles cannot read each other. Locally they share a server so a laptop does not run nine database processes. Production can point each `*_DB_URL` at its own instance without a code change. Cross-schema queries are forbidden.

Flyway runs in the service process for now. The runtime role can therefore change its own schema. A separate migrator role is the right production split once deploys are automated. It is recorded here so we do not pretend the current role split is the final one.

### Raw metric points do not go to PostgreSQL

The ingestion target is 1,000 events per second. That is on the order of 86 million rows a day if every point is stored. PostgreSQL keeps one-minute rollups, warning and error logs, and spans that are tied to an incident window. Prometheus, added in phase 4, is the metrics store. Redis holds the hot window that detection rules read if they need a shared cache. Phase 1 does not write those keys yet. The key contract is in `database-design.md`.

### Idempotency lives in Postgres

`processed_events.event_id` is the primary key. A duplicate insert is an acknowledgement, not a second side effect. Redis is not a second idempotency store. Using both would create a split decision when one of them is unavailable.

### No config server and no service mesh

Configuration is environment variables plus committed profile files. A config server would be a privileged dependency we do not need at this size. Timeouts and, later, circuit breakers live in the clients that make calls. A mesh can be reconsidered when there is more than one cluster and a measured reason.

### The model does not execute recovery

The AI engine may return the id of an action that already exists in the recovery registry. The recovery service rejects unknown ids. Arbitrary commands, shell text, and SQL from a model are out of contract. The package note in `com.sentinelops.recovery.action` records that rule before any executor exists.

### Spring Boot 3.5, not Boot 4

The requested platform is Spring Boot 3.x. Boot 4 is a different generation. This repo uses Boot 3.5.16 and Spring Cloud 2025.0.3, which is the 3.5 release train. The gateway uses `spring-cloud-starter-gateway-server-webflux`. The older `spring-cloud-starter-gateway` artifact is already deprecated on this release train.

### Shared jars stay small

`sentinel-common` has no Spring dependency. It holds the event envelope, topic contract, correlation id rule, idempotency-key rule, API error shape, and the environment policy. `sentinel-webmvc` and `sentinel-webflux` add HTTP concerns only: correlation header, public health, validation errors, and a locked-down security chain. There is no shared order entity. If two services need the same payload shape, it belongs in `contracts/`.

## Request path for commerce

Clients call the gateway. The gateway routes by path and applies the timeouts above. Order placement is a synchronous saga. The order service calls inventory and payment directly, with a 500 ms connect timeout and a 3 s response timeout. Those calls do not go back through the gateway.

1. The order service inserts `PENDING` with its lines. The idempotency key is unique. A second request with the same key and a different body is `409`.
2. It reserves stock. The downstream idempotency key is the order id. Insufficient stock becomes `FAILED` / `INSUFFICIENT_STOCK` and payment is not called.
3. It charges the total. Approval moves the order to `COMPLETED` and writes the `order.placed.v1` outbox row in that same transaction.
4. A decline releases the reservation and marks the order `COMPENSATED`. If the release fails, the order is `FAILED` / `RELEASE_FAILED`.
5. A terminal order is returned again without calling inventory or payment. An in-progress `PENDING` or `RESERVED` order resumes from the stored lines.

The publisher that sends the outbox row to `order-events` is phase 3. Nothing publishes yet.

Notification service records a dispatch when something calls `POST /api/notifications/dispatches`. The saga does not make that call. In phase 3 the notification service consumes `order-events`.

## Control-plane path

```mermaid
flowchart LR
  apps[Commerce services] --> metrics[application-metrics]
  apps --> logs[application-logs]
  apps --> traces[trace-events]
  apps --> health[service-health]
  metrics --> monitoring[monitoring-service]
  health --> monitoring
  metrics --> telemetry[telemetry-service]
  logs --> telemetry
  traces --> telemetry
  health --> telemetry
  monitoring --> signals[incident-signals]
  signals --> incident[incident-service]
  incident --> events[incident-events]
  events --> oncall[oncall-service]
  incident --> ai[ai-engine]
  incident --> recovery[recovery-service]
  recovery --> recoveryEvents[recovery-events]
  recoveryEvents --> incident
```

Phase 6 adds the call from incident-service to the AI engine. It is a synchronous request with a hard timeout under the 30 second RCA budget. The engine does not subscribe to Kafka. It receives the incident id and reads evidence through APIs, so it cannot accidentally become a second writer of incident state.

## Failure domains

- Telemetry storage can fail without stopping detection.
- Incident APIs can be slow without stopping paging, because on-call has its own process and its own consumer group.
- Recovery is a separate process so the code that mutates infrastructure is not in the same deployable as the code that explains an incident.
- The AI engine has no database and no cloud credentials.

## Security baseline

Health and info are public so a load balancer can probe a process. Every other route is denied outside the `local` and `test` profiles. The `local` profile is open on purpose and is refused when `SENTINELOPS_ENV=prod`. A production process must set both `SPRING_PROFILES_ACTIVE=prod` and `SENTINELOPS_ENV=prod`. There is no generated default password.

CSRF is disabled because authentication will be a bearer token, not a browser session. If a later design uses cookies, CSRF has to come back.

Health responses do not include component details except in the local profile. An unauthenticated health URL should not describe the database.

## What phase 1 deliberately leaves out

Kafka clients, OpenTelemetry, detection rules, RCA, recovery execution, the dashboard, chaos injection, Docker images for the Java services, Terraform, and GitHub Actions. Adding them before the boundaries above were written would freeze the wrong design.
