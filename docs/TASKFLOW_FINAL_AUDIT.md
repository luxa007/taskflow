# TaskFlow Final Audit (7 Dec 2026, night before demo)

Evidence tags: **TONIGHT** = seen in terminal output tonight. **CODE** = read in source. **TEAM-EVIDENCE** = recorded in docs/evidence, not re-run by me. **UNVERIFIED** = no proof yet.

## Architecture as actually implemented
- Core (Spring Boot :8080): modular monolith, Identity + Workspace modules, one Postgres (host port 5433). CODE, TONIGHT (health UP)
- Notification (Spring Boot :8081): separate repo `taskflow-notification`, own Postgres (host 5434), own REST API, Kafka consumer. CODE, TONIGHT (health UP)
- Kafka 3.8.0 (KRaft, single broker), one topic `taskflow.task-events`. CODE, TONIGHT (healthy)
- Frontend: React built and served by nginx on :3000. nginx routes `/api/notifications` to Notification and the rest of `/api` to Core (path-based reverse proxy, NOT a gateway). CODE
- No Eureka, no Kubernetes, no API gateway in the repo. Compose only.

## Feature status
| Area | Status | Evidence |
|---|---|---|
| Stack starts via docker compose | Working | TONIGHT: 6 containers up, Core healthy |
| Core and Notification health | Working | TONIGHT: both `{"status":"UP"}` |
| Event publish after commit, async, bounded timeouts | Implemented | CODE: KafkaEventPublisher, application-kafka.yml |
| Consumer with dedupe (processed_events PK = eventId) | Implemented | CODE: TaskEventConsumer, NotificationService, V2 migration |
| Retry 10 x 2 s on consumer failure, then skip | Implemented | CODE: KafkaConfig |
| Notification service down, Core still works | Claimed + recorded | TEAM-EVIDENCE: failure-modes-2026-11-22.txt, not-02-restart.txt |
| Kafka down, Core still works, event lost | Claimed + recorded | TEAM-EVIDENCE: failure-modes-2026-11-22.txt (B) |
| Duplicate events ignored | Implemented and tested | CODE + TONIGHT: NotificationFlowIntegrationTest sends the same eventId twice and passes |
| JWT secret guard (no default, refuses to start) | Implemented | CODE: application.yml comment, prod hardening commit #29 |
| Invalid JWT / unauthorized access | Working | TONIGHT: Notification API returns HTTP 401 with no token and with a garbage token |
| Maven tests | Passing | TONIGHT: Core 49 tests, 0 failures, BUILD SUCCESS; Notification 11 tests, 0 failures, BUILD SUCCESS (60 total) |
| e2e-kafka.sh | Passing | TONIGHT: run with `bash scripts/e2e-kafka.sh`; task 27 assigned, notification id 44 (TaskAssignedEvent) arrived from the Notification service on 8081 |
| verify-failure-modes.sh | Not re-run tonight | Not executable (Permission denied); use `bash scripts/...`. Team evidence from 22 Nov exists |
| Optional task "Instructions" field | Safe, committed | CODE: TaskController accepts `description` (max 2000) and Task stores it, matching the frontend maxLength |

## Risks
### CRITICAL
None found. Tests, e2e flow and health checks all pass tonight.

### HIGH
1. **Instructions field.** Backend support is confirmed and the change is committed on feature/task-description-form. Merge the PR so main matches what you demo.
2. **Fresh-machine dependency.** Compose builds Notification from `../taskflow-notification` and needs `.env` with JWT_SECRET and ADMIN_PASSWORD. If you demo from another laptop and it is missing, nothing starts.

### MEDIUM
3. Kafka down at publish time loses the event (no outbox). Documented limit; have the answer ready.
4. A message that fails all 10 retries is skipped (no dead-letter topic). Documented.
5. Public self-registration (`/api/auth/register`) is used by the manager "Create a new member" form; the server does not check the caller is a manager (docs/viva-prep.md #11). Role is forced to EMPLOYEE.
6. Frontend shows raw "Request failed (502)" when Notification is down. Do not open the Notifications page while demonstrating that outage unless you want to show it deliberately.
7. e2e left test data (task 27, "E2E task" entries and a notification) in the demo database. Harmless, but do not be surprised by it.
8. (Fixed tonight) docs/viva-prep.md #10 and #7 were stale: #10 said "idempotent consumers if not already covered": they ARE covered. Fix the wording so you do not contradict your own code.

### LOW
9. Shared symmetric JWT secret, 24 h token life, token in localStorage.
10. One partition, one consumer, one broker.
11. Notification has no compose healthcheck; Postgres/Kafka ports are published on the host; DB passwords are plain in compose (dev-grade).
12. Notifications are polled every 5 s, no push.

## Team integration
Git shows Core: 57 commits luxa007, 48 Tinotenda luciano. The notification repo's shortlog shows a single commit by luxa007. Git therefore cannot tell you who owned Identity, Workspace or Notification. Describe ownership by area and by decisions, not by claimed authorship. Integration evidence in history: EventPublisher abstraction with in-process fallback (then removal of the in-process Notification module, commit #28), contract samples tested in both repos, compose wiring (#22, #25), e2e script (#24), prod hardening (#29).
