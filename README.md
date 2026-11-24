# TaskFlow

Project and task management system, built as a modular monolith (Core) plus a separate
Notification microservice connected through Kafka. Academic project:
"Microservices Architecture for Scalable Applications".

## Architecture

| Component | Port | Role |
|---|---|---|
| Core (Spring Boot) | 8080 | Identity (users, auth) and Workspace (projects, tasks) modules. Publishes domain events to Kafka after commit. |
| Notification service (`taskflow-notification`) | 8081 | Consumes events from Kafka and stores notifications in its own PostgreSQL database. |
| Frontend (React, served by nginx) | 3000 | Routes `/api/notifications` to 8081 and every other `/api` call to Core. |
| Kafka | 9092 | Event transport between Core and the Notification service. |

## Run

Requires Docker, with the Notification service repo cloned next to this one as `../taskflow-notification`.

Create a `.env` file (start from `.env.example`; it is git-ignored) with a real secret and an admin password:

```bash
echo "JWT_SECRET=$(openssl rand -hex 32)" > .env
echo "ADMIN_PASSWORD=choose-a-password" >> .env
```

Then start everything:

```bash
docker compose up -d --build
```

Core refuses to start with the `prod` profile if `JWT_SECRET` is empty, the development
placeholder, or shorter than 32 bytes. Health check: `curl localhost:8080/actuator/health`.

## Tests

```bash
mvn clean verify
```

45 tests: unit tests, an architecture test that enforces module boundaries, event contract tests,
and a PostgreSQL migration test run under the `prod` profile (needs Docker for Testcontainers).

End-to-end check against the running stack: `scripts/e2e-kafka.sh`.

## Known limitations

- Events are published after the database commit, with no transactional outbox. If Kafka is
  unreachable at that moment, the event is logged as "Failed to publish" and lost. The API call
  still succeeds. A transactional outbox is the planned fix.
- The frontend shows the raw text "Request failed (502)" when the Notification service is down.
