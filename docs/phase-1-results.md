# Phase 1 results

Measured on 1 December 2026 on this workstation. Numbers below come from command output. Targets that were not executed are listed as not measured.

## Environment

| Item | Value |
| --- | --- |
| OS | Windows 11 (10.0.22631) |
| Java | 21.0.12.1 LTS, Oracle |
| Maven | 3.9.12, via `.\mvnw.cmd` |
| Python | 3.14.4 |
| pytest | 9.2.0 |
| Spring Boot | 3.5.16 |
| Spring Cloud | 2025.0.3 |
| Docker client | 29.5.2, API 1.54 |
| Docker engine | Unavailable. See below. |

## Repository

| Item | Count |
| --- | --- |
| Files, excluding build output | 162 |
| Java files | 52 |
| Java files under `src/test` | 23 |
| YAML files | 45 |
| Maven modules | 14 |
| JDBC services with Flyway `V1__baseline.sql` | 9 |
| PostgreSQL schemas declared | 9 |
| Kafka topics in `topics.txt` | 16 (8 primary, 8 dead-letter) |
| Python tests | 1 |

## Unit tests

Command: `mvn -B test` with Maven 3.9.12.

Result: **BUILD SUCCESS**. Finished 2026-12-01 11:19:25 -07:00. Wall time **47.067 s**. **23 tests, 0 failures, 0 errors, 0 skipped.**

| Module | Tests | Failures | Surefire time (s) | Reactor time (s) |
| --- | ---: | ---: | ---: | ---: |
| sentinel-common | 11 | 0 | 0.239 | 1.800 |
| sentinel-webmvc | 5 | 0 | 5.159 | 6.444 |
| sentinel-webflux | 5 | 0 | 5.313 | 7.609 |
| api-gateway | 2 | 0 | 6.373 | 12.168 |
| order-service | 0 | 0 | — | 9.064 |
| payment-service | 0 | 0 | — | 1.390 |
| inventory-service | 0 | 0 | — | 1.120 |
| notification-service | 0 | 0 | — | 1.048 |
| monitoring-service | 0 | 0 | — | 1.123 |
| telemetry-service | 0 | 0 | — | 1.021 |
| incident-service | 0 | 0 | — | 1.150 |
| recovery-service | 0 | 0 | — | 1.080 |
| oncall-service | 0 | 0 | — | 1.026 |
| Parent POM | — | — | — | 0.453 |

Surefire time is the sum of that module's test-class times. Reactor time includes compilation. JDBC modules have zero unit tests because their checks are named `*IT` and run only under `mvn verify`. `order-service` at 9.064 s is the first module that resolved the JDBC, Flyway, and Testcontainers dependencies. Later JDBC modules finished in 1.021–1.390 s.

### Test classes

| Class | Tests | Time (s) | What passed |
| --- | ---: | ---: | --- |
| `ApiErrorTest` | 1 | 0.115 | Violation list is copied |
| `EventEnvelopeTest` | 3 | 0.065 | Envelope accepted; schema version 0 rejected; unsafe correlation ids replaced |
| `PlatformTopicsTest` | 2 | 0.040 | `topics.txt` matches `PlatformTopics` |
| `EnvironmentPolicyTest` | 5 | 0.019 | `local` and `test` may omit the environment; `prod` must set it; `local`+`prod` is refused |
| `webmvc.EnvironmentStartupTest` | 1 | 0.683 | Process refuses to start on a non-local profile when `SENTINELOPS_ENV` is unset |
| `webmvc.LocalApiSecurityTest` | 2 | 3.754 | `GET /probe` is 200 and echoes `abc-12345`; `bad id` is replaced |
| `webmvc.LockedApiSecurityTest` | 2 | 0.722 | `GET /probe` is 401; `GET /actuator/health` is 200 |
| `webflux.EnvironmentStartupTest` | 1 | 0.701 | Same refusal as the servlet guard |
| `webflux.LocalApiSecurityTest` | 2 | 3.782 | Same correlation behavior on WebFlux |
| `webflux.LockedApiSecurityTest` | 2 | 0.830 | Same 401 / public health split |
| `ApiGatewayApplicationTest` | 2 | 6.373 | Health echoes `abc-12345`; route ids include `orders`, `payments`, `inventory`, `notifications` |

The first gateway run still used the deprecated starter. That run is the 6.373 s row above, and it emitted deprecation warnings for `spring-cloud-starter-gateway` and for `spring.cloud.gateway.*` keys.

## Gateway follow-up

After switching the artifact to `spring-cloud-starter-gateway-server-webflux` and the keys to `spring.cloud.gateway.server.webflux`, the command `mvn -B -pl services/api-gateway -am test` finished **BUILD SUCCESS** in **22.116 s**.

| Measurement | Value |
| --- | --- |
| Gateway tests | 2 passed, 0 failed |
| Surefire time | 6.600 s |
| Spring context startup | 4.588 s |
| Deprecation warnings in that log | 0 |

## AI engine

Command: `python -m pytest` from `ai-engine`, after `python -m pip install -e ".[dev]"`.

| Measurement | Value |
| --- | --- |
| Result | 1 passed |
| Time | 0.39 s |
| Assertion | `GET /health` returns 200 and `{"status":"ok","service":"ai-engine"}` |
| Warnings | 2, both from installed libraries (`anyio` pytest plugin, Starlette `httpx` deprecation). Neither is an assertion failure. |

## Docker

The engine did not accept API calls, so Compose and Testcontainers did not run.

| Attempt | Endpoint | Client wait | Result |
| --- | --- | ---: | --- |
| `docker info` on `desktop-linux` | `npipe:////./pipe/dockerDesktopLinuxEngine` | 37.477 s | HTTP 500 |
| `docker info` on `default` | `npipe:////./pipe/docker_engine` | 36.678 s | HTTP 500 |
| Docker Desktop restart | — | 55.659 s | Process restarted. The next `docker info` was still HTTP 500. |

`.\mvnw.cmd verify` was not run. The nine `*IT` classes, which start PostgreSQL 16 and Redis 7, have not been executed. `scripts/verify-local-stack.ps1` has not been executed. No topic list, schema list, or container health result exists yet.

## Engineering targets

These are the initial targets from the project brief. None of them have a measurement, because the pipeline that would produce them is not built.

| Target | Budget | Measured |
| --- | --- | --- |
| Telemetry ingestion | 1,000 events/s | Not measured |
| Incident detection | under 10 s | Not measured |
| RCA generation | under 30 s | Not measured |
| Idempotent incident creation | required | Not measured |
| Unapproved high-risk recovery | must not run | Registry is not implemented. The rule is documented in `recovery-workflows.md`. |
| Recovery verification before resolve | required | Not measured |
| Kafka consumer failure handling | required | Not measured |

## Failures fixed before the successful run

These runs failed and are not part of the 23 passing tests.

| Run | Result | Cause |
| --- | --- | --- |
| First `mvn test` | 1 failure in `webmvc.EnvironmentStartupTest` | Boot 3.5 loads environment post-processors from `META-INF/spring.factories`. The `.imports` file was ignored, so the guard never ran. |
| Next `mvn test` | Compilation error in `webflux.LocalApiSecurityTest` | `HeaderAssertions.value` requires the header name and a consumer. |
| `mvn test -rf :sentinel-webflux` | Dependency resolution error | `-rf` skips earlier modules and does not install them. A full reactor build is required. |
