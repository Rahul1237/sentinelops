# Phase 2 results

Measured on 1 December 2026 on this workstation. Numbers below come from command output. A status code or database effect that no test exercised is listed as not measured.

## Environment

Same workstation and toolchain as [phase 1](phase-1-results.md).

| Item | Value |
| --- | --- |
| OS | Windows 11 (10.0.22631) |
| Java | 21.0.12.1 LTS, Oracle |
| Maven | 3.9.12, via `.\mvnw.cmd` |
| Spring Boot | 3.5.16 |
| Spring Cloud | 2025.0.3 |
| Docker client | 29.5.2, API 1.54 |
| Docker engine | Unavailable. See below. |

## What this phase added

The order service places an order by calling inventory, then payment. Both calls use a 500 ms connect timeout and a 3 s response timeout, and they go directly to those services. On approval, `COMPLETED` and one `order.placed.v1` outbox row commit in the same transaction. `published_at` stays null. The publisher is still phase 3.

A stock rejection stops before payment. A declined charge releases the reservation. Notification records a dispatch only when its own HTTP API is called.

## Unit tests

Command: `.\mvnw.cmd -B test` from the repository root.

Result: **BUILD SUCCESS**. Finished 2026-12-01 11:46:02 -07:00. Wall time **36.598 s**. **37 tests, 0 failures, 0 errors, 0 skipped.**

Phase 1's full reactor run was 23 tests in 47.067 s. This run is 14 tests larger. Surefire time below is the sum of that module's test-class times from this log. Reactor time includes compilation.

| Module | Tests | Failures | Surefire time (s) | Reactor time (s) |
| --- | ---: | ---: | ---: | ---: |
| sentinel-common | 13 | 0 | 0.256 | 2.190 |
| sentinel-webmvc | 6 | 0 | 6.725 | 8.033 |
| sentinel-webflux | 5 | 0 | 4.834 | 5.990 |
| api-gateway | 2 | 0 | 5.860 | 6.864 |
| order-service | 7 | 0 | 1.678 | 5.285 |
| payment-service | 0 | 0 | — | 1.616 |
| inventory-service | 4 | 0 | 1.360 | 3.471 |
| notification-service | 0 | 0 | — | 1.117 |
| monitoring-service | 0 | 0 | — | 0.169 |
| telemetry-service | 0 | 0 | — | 0.144 |
| incident-service | 0 | 0 | — | 0.166 |
| recovery-service | 0 | 0 | — | 0.151 |
| oncall-service | 0 | 0 | — | 0.145 |
| Parent POM | — | — | — | 0.477 |

Payment and notification have no `*Test` classes. Their checks are `*IT` and run only under `mvn verify`.

### Every test class in the successful run

| Class | Tests | Time (s) | What passed |
| --- | ---: | ---: | --- |
| `ApiErrorTest` | 1 | 0.122 | Violation list is copied |
| `EventEnvelopeTest` | 3 | 0.063 | Envelope accepted; schema version 0 rejected; unsafe correlation ids replaced |
| `IdempotencyKeysTest` | 2 | 0.010 | `order-1234` accepted; `bad key` and `short` rejected |
| `PlatformTopicsTest` | 2 | 0.042 | `topics.txt` matches `PlatformTopics` |
| `EnvironmentPolicyTest` | 5 | 0.019 | `local` and `test` may omit the environment; `prod` must set it; `local`+`prod` is refused |
| `webmvc.EnvironmentStartupTest` | 1 | 0.845 | Non-local profile with `SENTINELOPS_ENV` unset refuses to start |
| `webmvc.LocalApiSecurityTest` | 2 | 4.527 | `GET /probe` is 200 and echoes `abc-12345`; `bad id` is replaced |
| `webmvc.LockedApiSecurityTest` | 2 | 1.149 | `GET /probe` is 401; `GET /actuator/health` is 200 |
| `webmvc.ValidationErrorsTest` | 1 | 0.204 | `POST /probe` with a blank name is 400, code `validation_failed`, field `name` |
| `webflux.EnvironmentStartupTest` | 1 | 0.699 | Same refusal as the servlet guard |
| `webflux.LocalApiSecurityTest` | 2 | 3.375 | Same correlation behavior on WebFlux |
| `webflux.LockedApiSecurityTest` | 2 | 0.760 | Same 401 / public health split |
| `ApiGatewayApplicationTest` | 2 | 5.860 | Health echoes `abc-12345`; route ids include `orders`, `payments`, `inventory`, `notifications` |
| `PlaceOrderServiceTest` | 7 | 1.678 | Saga decisions below. Mocks stand in for inventory, payment, and the database |
| `InventoryServiceTest` | 4 | 1.360 | Stock decisions below. Mocks stand in for the repositories |

Class times sum to 37 tests: 13 + 6 + 5 + 2 + 7 + 4.

### Saga decisions locked by `PlaceOrderServiceTest`

These tests do not open a socket and do not assert an HTTP status. The controller maps the resulting order status to 201, 200, 402, 409, or 503. That mapping was not requested in this run.

| Test | Asserted result |
| --- | --- |
| `happyPathReservesThenChargesThenCompletes` | Status `COMPLETED`, `replayed` false, `complete` called once |
| `stockFailureDoesNotCharge` | Status `FAILED`, code `INSUFFICIENT_STOCK`, `charge` not called |
| `dependencyOutageStopsBeforePayment` | Code `DEPENDENCY_UNAVAILABLE`, `charge` not called |
| `declinedPaymentReleasesTheReservation` | Status `COMPENSATED`, code `PAYMENT_DECLINED`, `release` called, `complete` not called |
| `releaseFailureAfterDeclineIsRecorded` | Code `RELEASE_FAILED`, `markCompensated` not called |
| `completedReplayDoesNotCallDownstream` | `replayed` true, no insert, no reserve, no charge |
| `reusedKeyWithADifferentBodyConflicts` | `IdempotencyConflictException` |

### Stock decisions locked by `InventoryServiceTest`

| Test | Asserted result |
| --- | --- |
| `reserveDecreasesAvailableStockInSkuOrder` | `WIDGET-1` is reserved before `WIDGET-2` when the request lists `WIDGET-2` first |
| `secondReserveForTheSameOrderDoesNotMoveStockAgain` | `replayed` true, `reserve` not called |
| `insufficientStockRollsTheRequestBackToTheCaller` | `InsufficientStockException` when the update matches 0 rows |
| `duplicateSkuIsRejectedBeforeAnyUpdate` | `BadRequestException`, `reserve` not called |

### The one new HTTP assertion

`ValidationErrorsTest` starts the webmvc test application and calls `POST /probe` with `{"name":""}`. The response is HTTP 400. The body code is `validation_failed` and the first violation field is `name`. Time: 0.204 s.

## Repository census

Command: PowerShell recursive file count, excluding paths that contain `target`, `.git`, `egg-info`, or `node_modules`. Taken after these docs were added.

| Item | Count |
| --- | ---: |
| Files | 231 |
| Java files | 101 |
| Java files under `src/test` | 27 |
| YAML files | 45 |
| SQL files | 13 |
| `V2__*.sql` migrations | 4 |
| Markdown files | 10 |
| Maven modules | 14 |

Phase 1 recorded 162 files and 52 Java files under its own exclusion rule. The two censuses are not a subtraction: this one also skips `.git` and `egg-info`.

## Runs that failed before the successful one

These are not part of the 37 passing tests.

| Run | Finished | Maven time | Result |
| --- | --- | ---: | --- |
| `.\mvnw.cmd -B test` | 2026-12-01 11:43:54 -07:00 | 28.179 s | BUILD FAILURE. `order-service` did not compile. `CommerceClients` declared `response` twice. Modules after order were skipped. Common (13), webmvc (6), webflux (5), and gateway (2) had already passed. |
| `.\mvnw.cmd -B test` | 2026-12-01 11:44:42 -07:00 | 24.754 s | BUILD FAILURE. `PlaceOrderServiceTest` did not compile: `when(...).thenThrow` on a `void` method. `order-service` reactor time in that log was 2.895 s. Later modules were skipped. |

## Docker

`docker info --format "{{.ServerVersion}}"` printed no version. The shell recorded exit code 0 for both attempts. The text on stdout was:

```text
request returned 500 Internal Server Error for API route and version http://%2F%2F.%2Fpipe%2FdockerDesktopLinuxEngine/v1.54/info, check if the server supports the requested API version
```

| Attempt | Started (MST) | Elapsed | Printed result |
| --- | --- | ---: | --- |
| 1 | 11:46:06 | 1089.799 s | HTTP 500, no server version |
| 2 | 12:04:15 | 55.521 s | HTTP 500, no server version |

`docker compose up` was not run. `.\mvnw.cmd verify` was not run. `scripts/verify-local-stack.ps1` was not run.

## Integration tests that exist and were not executed

Failsafe runs `*IT` on `mvn verify`. Surefire does not. None of these methods have a result.

| Class | Methods waiting on Docker |
| --- | --- |
| `InventoryServiceApplicationIT` | Health and correlation; reserve 2 of `WIDGET-1`, replay, reject quantity 1000 with stock unchanged, release back to 100 |
| `PaymentServiceApplicationIT` | Health and correlation; approve, replay the same key with `X-Force-Decline: true` and stay `APPROVED`, decline a new key with 402, approve a third key |
| `NotificationServiceApplicationIT` | Health and correlation; record an `EMAIL` dispatch, replay it, list it by order id |
| `OrderServiceApplicationIT` | Health and correlation only. The saga is covered by `PlaceOrderServiceTest` |
| Six other service `*IT` classes | Health and correlation only |

Hibernate `ddl-auto: validate` against PostgreSQL was not executed, because that check runs inside these IT contexts.

## Engineering targets

Unchanged from phase 1. The pipeline that would produce them is not built.

| Target | Budget | Measured |
| --- | --- | --- |
| Telemetry ingestion | 1,000 events/s | Not measured |
| Incident detection | under 10 s | Not measured |
| RCA generation | under 30 s | Not measured |
| Idempotent incident creation | required | Not measured |
| Unapproved high-risk recovery | must not run | Registry is not implemented |
| Recovery verification before resolve | required | Not measured |
| Kafka consumer failure handling | required | Not measured |
| Order placement against PostgreSQL | required for verify | Not measured |
