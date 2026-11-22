# TaskFlow: architecture decisions and trade-offs

Companion to the architecture diagram. Each row says what was chosen, why, what it costs, and what
would change in production. Evidence references point at files in this repository or in
`taskflow-notification`.

## Shape of the system

- **Core service** (Spring Boot): Identity and Workspace modules in one deployable, one PostgreSQL database.
- **Notification service** (Spring Boot, separate repository): Kafka consumer plus notifications API, its own PostgreSQL database.
- **Kafka**: one topic, `taskflow.task-events`. It is the only channel between the two services.
- **nginx frontend container**: serves the React build and routes `/api/notifications` to the Notification service and the rest of `/api` to Core.

## Decisions

| # | Decision | Why | Cost / limit | Production change |
|---|---|---|---|---|
| 1 | Core is a modular monolith (Identity + Workspace); only Notification is a separate service | Users, projects and tasks change together in transactions; notifications are naturally asynchronous | Identity and Workspace share one deployable and one database | Extract Identity if it needs its own scaling; `UserModuleApi` then gets a REST client |
| 2 | Module boundaries enforced by `ModuleBoundaryTest` (ArchUnit) and `*ModuleApi` contracts | A boundary that the build enforces stays true; extraction stays a configuration change | Rules cover package dependencies only | Add cycle checks per module |
| 3 | Database per service for Notification; schema per module inside Core; no cross-schema foreign keys | Services own their data; modules refer to each other by ID only | Core's two modules still share one database | Separate Identity database on extraction |
| 4 | Schema changes only through Flyway; `ddl-auto: validate` in prod; `ProdProfileConfigTest` guards the prod settings | Same migrations everywhere; the tests run on the migrated schema | Dev and tests use H2, so Postgres-only issues show up only in the Testcontainers test and in Docker | Run the whole suite on PostgreSQL |
| 5 | Events are self-contained; Core chooses the recipient; Notification never calls Core | No synchronous coupling, no runtime dependency in either direction | Payloads duplicate some data (task title) | Schema registry if the contract grows |
| 6 | Event contract: topic, key = `taskId`, headers `eventType` and `schemaVersion`, sample JSON parsed by tests on both sides | Both repositories fail a build if the contract drifts | Samples are copied by hand | Publish the samples as a versioned artifact |
| 7 | Core publishes after the database commit, without an outbox | A rolled-back task never produces an event; a Kafka problem never fails a task operation | If Kafka is down at that moment the event is lost (at-most-once from Core). Measured: with Kafka stopped Core finished its steps, the producer gave up after 6 s and logged an ERROR with the task id, and the notification count stayed unchanged (`docs/evidence/failure-modes-2026-11-22.txt`) | Transactional outbox |
| 8 | Idempotent consumer: `processed_events` primary key = `eventId`, written in the same transaction as the notification | Kafka delivers at least once; deduplication makes the effect once | One extra table and write per event | Cleanup job for old rows |
| 9 | Bad messages (malformed, missing fields, unknown type) are logged and skipped; database failures are retried 10 times, 2 s apart, then skipped | One bad message must not stop the consumer; transient failures should not lose events | A message that fails all retries is dropped | Dead-letter topic |
| 10 | One partition, one consumer group member | Ordering per task is guaranteed; throughput is not a goal here | No horizontal scaling of the consumer | More partitions; keying by `taskId` keeps per-task order |
| 11 | JWT issued by Core, verified by Notification with a shared HMAC secret (`JWT_SECRET`) | No call between services to authenticate | Any holder of the secret can mint tokens; the role in the token can be stale until it expires (24 h); the browser keeps the token in `localStorage` | Asymmetric signing with published keys, short-lived tokens with refresh, httpOnly cookie |
| 12 | nginx routes by path; it is not an API gateway | One origin for the browser, so no CORS; two static rules | No authentication, aggregation, rate limiting or service discovery at that layer | A real gateway if those become requirements |
| 13 | Secrets only from the environment; no default JWT secret in prod; `.env` is not committed; dev admin only in the dev profile | Safe defaults for the deployed configuration | Local `.env` still has to be created by hand | Secret manager |
| 14 | CI fails if Docker is unavailable | Testcontainers tests cannot be skipped silently | Slower builds (about 75 s) | Cache images |

## How the system was verified

- Unit: the task state machine (`TaskStateMachineTest`).
- Contract: sample JSON parsed by both repositories (`EventContractTest`, `EventSamplesTest`).
- Integration: real Kafka and PostgreSQL via Testcontainers in both repositories (`KafkaLifecycleIntegrationTest`, `NotificationFlowIntegrationTest`).
- Architecture: `ModuleBoundaryTest`. Configuration: `ProdProfileConfigTest`.
- System: `scripts/e2e-kafka.sh` against the Docker Compose stack; `scripts/verify-failure-modes.sh` for the failure scenarios.

## Known limits (state them before an examiner finds them)

1. Events published while Kafka is down are lost; there is no outbox.
2. A message that fails all retries is dropped; there is no dead-letter topic.
3. Core's Identity and Workspace modules share one database.
4. The JWT secret is shared and symmetric; roles can be stale until a token expires.
5. One partition and one consumer; the consumer does not scale out.
6. Notifications are polled by the browser every 5 seconds; there is no push channel.
