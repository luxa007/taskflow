# TaskFlow Demo Day Checklist

## Verified on 7 Dec 2026
- Core: 49 tests, 0 failures. Notification: 11 tests, 0 failures.
- `bash scripts/e2e-kafka.sh`: Core to Kafka to Notification works end to end.
- Notification API returns 401 with no token and with a garbage token.
- Both /actuator/health endpoints UP; all six containers running.
- Instructions field committed (backend accepts description, max 2000).

## Before the demo
- [ ] Merge the feature/task-description-form PR into main; `git checkout main && git pull`.
- [ ] Rehearse docs/TASKFLOW_LIVE_DEMO_SCRIPT.md twice with a timer, including `docker compose stop notification-service` and `start`.
- [ ] Confirm manager and employee logins work, with two browser windows ready (normal and private).
- [ ] Charge laptop, bring charger, test projector/HDMI, close unused apps.

## Morning of demo
- [ ] `docker compose ps`: all up, Core healthy.
- [ ] `curl -s localhost:8080/actuator/health; curl -s localhost:8081/actuator/health`: both UP.
- [ ] Open http://localhost:3000 and log in as both users.
- [ ] Terminal ready: Kafka console consumer command, notification logs grep, compose stop/start.
- [ ] Tabs open: docs/evidence, docs/architecture-decisions.md, docs/viva-prep.md.
- [ ] Backup plan: do not debug live; show evidence files and walk the code.

## Concepts to know cold
Topic, key, partition; consumer group and offset; at-least-once vs idempotency; publish after commit; outbox pattern; modular monolith vs microservices; JWT with shared HMAC secret; database per service; reverse proxy vs API gateway.
