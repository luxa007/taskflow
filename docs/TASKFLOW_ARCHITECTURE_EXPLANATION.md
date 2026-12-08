# TaskFlow Architecture Explanation

## Diagram (as implemented)
```
                 Browser (React, served by nginx :3000)
                  |  /api/*                 |  /api/notifications
                  v                         v
        +-------------------+      +------------------------+
        | Core :8080        |      | Notification :8081     |
        | Identity module   |      | REST API (reads)       |
        | Workspace module  |      | @KafkaListener consumer|
        +---------+---------+      +-----------+------------+
                  |                            |
          Core Postgres :5433          Notification Postgres :5434
                  |                            ^
                  | publish after commit       | consume (group notification-service)
                  +-------> Kafka: taskflow.task-events <-------+
```
nginx is a path-based reverse proxy and static file server. The browser still talks to two separate APIs. No API gateway, no Eureka, no Kubernetes.

## What each part owns
- **Identity (inside Core):** users, registration/login, JWT issuing, roles (ADMIN, PROJECT_MANAGER, EMPLOYEE).
- **Workspace (inside Core):** projects, membership, tasks, assignment, submission, review. Publishes events through `EventPublisher`.
- **Notification (separate service):** consumes events, stores notifications, serves them over REST, deduplicates by eventId.
- **Kafka:** the only channel between Core and Notification.

## Boundaries (evidence)
- Separate databases; each service gets its own DATABASE_URL in docker-compose.yml.
- No Core to Notification calls and no Notification to Core calls. Events are self-contained (DomainEvent doc comment).
- Inside Core, `ModuleBoundaryTest` (ArchUnit) and `*ModuleApi` contracts keep Identity and Workspace separate; modules reference each other by ID only (architecture-decisions.md #2, #3).
- Core selects the transport by property: `taskflow.events.transport=kafka` activates KafkaEventPublisher; otherwise InProcessEventPublisher.

## Why each decision (use the project as the answer)
- **Modular monolith for Core:** users, projects and tasks change together in transactions. Splitting them would add network calls for no gain.
- **Notification separate:** it is naturally asynchronous and failure-tolerant. Core must never wait on it.
- **Separate DB:** Notification owns its data; no cross-service SQL.
- **Kafka:** decouples delivery from the request, buffers events when Notification is down.
- **Async:** a notification problem must not fail a task operation.
- **No gateway:** two services, two static rules. nginx already gives one origin and no CORS. A gateway adds a component with no requirement behind it.
- **No Eureka:** two fixed services addressed by Docker DNS names. Discovery solves a problem we do not have.

## Modular monolith vs microservices
Modular monolith: one deployable, one DB, strong internal module boundaries, in-process calls. Microservices: independently deployable services, each owns its data, communicate over the network. TaskFlow is a hybrid: only the part that benefits (Notification) was extracted.

## Disadvantages (say them yourself)
Identity and Workspace share one deployable and DB. No outbox, so an event is lost if Kafka is down at publish time. No dead-letter topic. Shared HMAC JWT secret. One partition, one consumer. Two APIs for the frontend.

## When a service goes down
- Notification down: Core works; Kafka retains events; consumer catches up on restart (team evidence: 15 to 16 notifications within 29 s).
- Kafka down: Core still returns success; publish gives up after about 6 s and logs ERROR with task id; that event is lost.
- Core down: no new events; existing notifications remain readable via Notification, if the token is still valid.
- Notification DB down: consumer throws, error handler retries every 2 s up to 10 times.

## Preventing tight coupling
Event contract (topic, key=taskId, headers eventType and schemaVersion) documented in docs/events.md and sample-tested in both repos; no shared code library; no shared DB; recipient chosen by Core, so Notification needs no Core lookup.

## Future scaling
More partitions (keyed by taskId keeps per-task order) and more consumers; transactional outbox; dead-letter topic; asymmetric JWT signing; extract Identity if needed; a real gateway if auth/rate limiting at the edge becomes a requirement; push (WebSocket or SSE) instead of 5 s polling.
