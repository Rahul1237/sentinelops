# Coding conventions

## Modules

- Java package root is `com.sentinelops`.
- A service scans its own package only. Shared behavior is an auto-configuration in `sentinel-webmvc` or `sentinel-webflux`, not a class copied into each service.
- `sentinel-common` must not depend on Spring, Jackson, or a database driver.
- Commerce services do not depend on control-plane services. The gateway does not depend on servlet libraries.
- Domain code does not read another service's schema. There is no "shared database" exception.

## HTTP

- Commerce writes require `Idempotency-Key`. The same key with the same body returns the stored result. The same key with a different order body is a conflict.
- Errors use `ApiError`. Do not return a bare string or a stack trace.
- Propagate `X-Correlation-Id`. Do not invent a second correlation header.
- Timeouts are explicit on every outbound call. The gateway defaults are 500 ms connect and 3 s response. Service-to-service calls in phase 2 use the same budget unless a call has a measured reason to differ.
- `open-in-view` stays off.

## Data

- Schema changes are Flyway migrations in the service that owns the table. Migrations are forward-only.
- Entity classes map the current schema. `ddl-auto` stays `validate`.
- Money is `numeric` plus an ISO currency code, not a floating-point column.
- Timestamps are timezone-aware UTC.

## Events

- Producers write the outbox in the same transaction as the state change.
- Consumers insert `processed_events` in the same transaction as their own state change.
- New event types are constants on `EventTypes` and a row in `topics.txt` when they need a new topic. The manifest test is the check.
- Do not put secrets or full request bodies into logs or event payloads.

## Configuration

- `application.yml` has no passwords.
- `application-local.yml` may contain the documented local passwords. It is not a profile for shared environments.
- `application-prod.yml` reads secrets from the environment and has no defaults for them.
- A process with `SENTINELOPS_ENV=prod` must not also use the `local` profile. The environment policy enforces this before the port opens.

## Tests

- Pure tests are `*Test` and run with `mvn test`.
- Tests that need Docker are `*IT` and run with `mvn verify`.
- Prefer a contract test over a test that only asserts a framework started. The service integration tests assert health and correlation because those are the behaviors this phase owns.
- Do not claim a test passed unless it was executed.

## Logging

- One console line contains the time, level, service name, and correlation id.
- Structured JSON logging arrives with OpenTelemetry in phase 4, not as a second format invented per service.

## Dependencies

- Versions for Spring are managed by the Boot and Cloud BOMs.
- Add a library when a feature needs it. Do not add a graph database, a service mesh, or a config server speculatively.
- The AI engine does not depend on the OpenAI client until phase 6 has a prompt and a schema to validate.
