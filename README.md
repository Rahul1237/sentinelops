# SentinelOps

SentinelOps is a control plane for detecting incidents, explaining them from evidence, and running recovery actions that were approved ahead of time.

Phase 1 built the service boundaries, shared contracts, and the local PostgreSQL, Redis, and Kafka stack. Phase 2 adds the commerce saga: an order reserves stock, charges payment, and on success writes an unpublished `order.placed.v1` outbox row. Kafka clients, detection, the AI analysis, recovery execution, and the dashboard are still later phases. The design they have to fit is in [docs/architecture.md](docs/architecture.md). Measured numbers are in [docs/phase-1-results.md](docs/phase-1-results.md) and [docs/phase-2-results.md](docs/phase-2-results.md).

## Layout

```text
services/            Java services. The gateway and nine JDBC services.
libs/                Shared contracts and HTTP policy. No shared domain model.
ai-engine/           FastAPI process. Health only.
contracts/events/    JSON Schema for the Kafka envelope.
infrastructure/docker/  Postgres init and the Kafka topic manifest.
docs/                Architecture, data, events, APIs, recovery rules, conventions.
```

Empty directories for later phases (`frontend/`, `chaos/`, `infrastructure/terraform/`, `tests/`) are reserved on purpose.

## Runtime

- Java 21
- Spring Boot 3.5.16
- Spring Cloud 2025.0.3
- Python 3.12 or newer for the AI engine
- PostgreSQL 16, Redis 7, Kafka 3.9 in KRaft mode

Spring Boot 4 is current upstream and is not used. The project standard is the 3.x line, and Spring Cloud 2025.0 is the train that matches Boot 3.5.

## Local infrastructure

Docker Desktop has to be running.

```powershell
docker compose up -d
docker compose ps
```

PostgreSQL listens on `localhost:5432`, Redis on `localhost:6379`, and Kafka on `localhost:9092`. Containers reach Kafka at `kafka:19092`. Topics are created by `kafka-init` from `infrastructure/docker/kafka/topics.txt`. Automatic topic creation is off.

Check the stack:

```powershell
./scripts/verify-local-stack.ps1
```

Local database passwords are in `.env.example` and `application-local.yml`. They are workstation defaults, not secrets for any other environment. Copy `.env.example` to `.env` only when you want different values. Compose already defaults to the same ones.

Reset the database volume if init did not run, for example after editing the init script:

```powershell
docker compose down -v
docker compose up -d
```

## Java services

Java 21 is required. Maven Wrapper downloads Maven 3.9.12 on first use.

```powershell
.\mvnw.cmd test
.\mvnw.cmd verify
```

`.\mvnw.cmd test` runs unit tests and does not need Docker. `.\mvnw.cmd verify` also runs the `*IT` classes, which start PostgreSQL and Redis through Testcontainers. Docker has to be running for that.

Run one service against the compose stack:

```powershell
.\mvnw.cmd -pl services/order-service spring-boot:run "-Dspring-boot.run.profiles=local"
```

The local profile is open and is rejected when `SENTINELOPS_ENV=prod`. A production start is `SPRING_PROFILES_ACTIVE=prod` and `SENTINELOPS_ENV=prod`, plus that service's database and Redis variables. There is no default password on that path.

| Service | Port | Health |
| --- | --- | --- |
| api-gateway | 8080 | `http://localhost:8080/actuator/health` |
| order-service | 8081 | `http://localhost:8081/actuator/health` |
| payment-service | 8082 | `http://localhost:8082/actuator/health` |
| inventory-service | 8083 | `http://localhost:8083/actuator/health` |
| notification-service | 8084 | `http://localhost:8084/actuator/health` |
| monitoring-service | 8085 | `http://localhost:8085/actuator/health` |
| telemetry-service | 8086 | `http://localhost:8086/actuator/health` |
| incident-service | 8087 | `http://localhost:8087/actuator/health` |
| recovery-service | 8088 | `http://localhost:8088/actuator/health` |
| oncall-service | 8090 | `http://localhost:8090/actuator/health` |

The gateway routes `/api/orders/**`, `/api/payments/**`, `/api/inventory/**`, and `/api/notifications/**` to the commerce services. Request and response shapes, status codes, and the idempotency rules are in [docs/api-specification.md](docs/api-specification.md).

## AI engine

```powershell
cd ai-engine
python -m pip install -e ".[dev]"
python -m pytest
python -m uvicorn app.main:app --port 8091
```

`GET /health` returns `{"status":"ok","service":"ai-engine"}`. There is no model client in this phase.

## Further reading

- [Architecture](docs/architecture.md)
- [Database design](docs/database-design.md)
- [Kafka events](docs/kafka-events.md)
- [HTTP surface](docs/api-specification.md)
- [Recovery contract](docs/recovery-workflows.md)
- [Conventions](docs/coding-conventions.md)
- [Phase 1 measured results](docs/phase-1-results.md)
- [Phase 2 measured results](docs/phase-2-results.md)

## Phase 1 checklist

- [x] Boundaries and failure domains written down
- [x] Maven reactor for the gateway, nine JDBC services, and three shared libraries
- [x] Schema-per-service PostgreSQL, Redis with a password, KRaft Kafka, topic manifest
- [x] Correlation id, public health, and a production security chain that fails closed
- [x] Outbox and consumer idempotency tables. The order service writes an unpublished row; nothing publishes yet
- [ ] Kafka producers and consumers
- [ ] Detection, RCA, recovery execution, dashboard, chaos, cloud deploy

## Phase 2

Order placement reserves stock, charges payment, and on success commits `COMPLETED` together with an `order.placed.v1` outbox row. A decline releases the reservation. Notification has its own dispatch API and is not part of that decision. Measured unit-test results are in `docs/phase-2-results.md`. PostgreSQL integration tests are written and were not executed, because Docker still returned HTTP 500.

## Troubleshooting

**Docker pipe is missing or `docker info` returns 500.** Start Docker Desktop and wait until `docker info` prints a server version. A 500 from `dockerDesktopLinuxEngine` means the engine is up in process list but not accepting API calls yet. Compose and Testcontainers both need that API.

**Kafka clients time out after a successful connection.** Host code must use `localhost:9092`. Code inside Compose must use `kafka:19092`. The advertised listeners are different on purpose.

**Postgres roles are missing.** The init script runs only when the data volume is created. `docker compose down -v` and start again.

**A service exits immediately with `SENTINELOPS_ENV`.** The `prod` profile, and any profile other than `local` or `test`, must set `SENTINELOPS_ENV`. The `local` profile cannot be combined with `SENTINELOPS_ENV=prod`.

**Port 5432, 6379, or 9092 is already taken.** Stop the other process or change the host mapping in `docker-compose.yml`. Do not point a service at an unrelated local database.

**`.\mvnw.cmd verify` cannot find a Docker environment.** Testcontainers uses the same Docker engine as Compose. Unit tests still run with `.\mvnw.cmd test`. The 1 December 2026 runs are recorded in `docs/phase-1-results.md` and `docs/phase-2-results.md`.
