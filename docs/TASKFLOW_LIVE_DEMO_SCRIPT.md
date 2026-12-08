# TaskFlow Live Demo Script (about 7 minutes)

Prepare before entering: stack up, a manager account, an employee account and a project that already exists; two browser windows (normal + private) logged in as manager and employee; a terminal in ~/projects/taskflow with the Kafka and logs commands ready. Rehearse tonight; do not invent steps tomorrow.

| Min | Open / do | Evaluator sees | Say | Proves |
|---|---|---|---|---|
| 0:00 | Slide or voice | none | "TaskFlow lets a manager run projects: add members, create and assign tasks, review submissions, and notifies people when things change." | Purpose |
| 0:30 | localhost:3000 login as manager | Projects page | "React frontend. Login gets a JWT from Core; every request carries it." | Identity, JWT |
| 1:15 | Open project, show members, create a task, assign to the employee | Task card | "Workspace module in Core: membership and assignment rules are enforced server side." | Workspace |
| 2:15 | Terminal: kafka-console-consumer command | JSON with eventId, taskId, recipientUserId; headers eventType | "That assignment became an event on topic taskflow.task-events, published after the DB commit." | Producer, topic, contract |
| 3:00 | Employee window: Notifications page (wait up to 5 s) | Assignment notification | "Notification is a separate service with its own database. It consumed the event and stored this." | Consumer, separate DB |
| 3:45 | Terminal: notification logs grep Stored | "Stored TaskAssignedEvent ... for user" | "eventId makes processing idempotent; duplicates are ignored." | Idempotency |
| 4:15 | `docker compose stop notification-service`; manager assigns another task | Task assigned, success | "Notification is down and Core still works." | Fault isolation |
| 5:15 | `docker compose start notification-service`, wait about 30 s, refresh employee notifications | Missed notification appears | "Kafka held the event; the consumer caught up." | Durability, async |
| 6:00 | `curl -i localhost:8081/api/notifications` | 401 (confirm tonight) | "Both services validate the same JWT. No token, no access." | Security |
| 6:30 | Close | none | "Modular monolith plus one extracted service. Known limit: no outbox, so an event is lost if Kafka is down at publish; next step is a transactional outbox." | Honesty, depth |

Do not open the Notifications page while the service is stopped (UI shows a raw 502 message).

## Backup plan
- Kafka or a service fails live: do not debug on stage. Run `docker compose ps`; if one container is down, `docker compose up -d`.
- Still broken: show `docs/evidence/` (failure-modes-2026-11-22.txt, not-02-restart.txt, screenshots), the contract tests, and walk the code: WorkspaceService, KafkaEventPublisher, TaskEventConsumer, NotificationService.
- Last resort: run `./scripts/e2e-kafka.sh` output saved from tonight and the test report.
