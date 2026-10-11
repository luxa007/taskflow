# Local setup for the Notification team

Start the shared infrastructure from the Core repository root:

    docker compose up -d

| Service | Address | Notes |
|---|---|---|
| Kafka | `localhost:9092` | Single node, topic `taskflow.task-events` is created on first publish |
| Postgres | `localhost:5433` | Database, user and password are all `taskflow`. 5433 avoids clashing with a local Postgres on 5432 |

Watch the topic:

    docker compose exec kafka /opt/kafka/bin/kafka-console-consumer.sh --bootstrap-server localhost:9092 --topic taskflow.task-events --from-beginning --property print.key=true --property print.headers=true

Run Core so it publishes to Kafka:

    SPRING_PROFILES_ACTIVE=dev,kafka mvn spring-boot:run

## Date format

`occurredAt` is an ISO-8601 UTC string. Core writes nanosecond precision, for example
`2026-10-11T08:39:18.966032634Z`, while the sample files show whole seconds. Parse it as an
`Instant`. Do not compare it as an exact string.

The full contract is in `docs/events.md`.
