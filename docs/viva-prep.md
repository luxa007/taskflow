# Viva preparation

Answers are grounded in the evidence under `docs/evidence/`. Check each number against its file before the viva.

1. **Why a modular monolith first?** Domain boundaries (membership, tasks, workflow) were settled before extraction. Only the Notification service was extracted, behind an EventPublisher abstraction, so the split cost one service and not a rewrite.
2. **Why Kafka?** Task changes must not wait on notification delivery. Core publishes after the database commit and the Notification service consumes asynchronously.
3. **What if the Notification service is down?** Evidence: `failure-modes-2026-11-22.txt` (A) and `not-02-restart.txt`. Core still accepts the change (HTTP 200) and Kafka holds the event. The notification is stored after the service restarts (count 15 to 16 in 29 s).
4. **What if Kafka is down?** Evidence: `failure-modes-2026-11-22.txt` (B). Core still succeeds, but the publish times out and the event is lost. This is the documented limit of having no transactional outbox.
5. **How would you fix that?** Transactional outbox: write the event to an outbox table in the same transaction as the change, and have a relay publish it to Kafka. The event is then retried and not lost.
6. **How is access controlled?** JWT login, roles (PROJECT_MANAGER, EMPLOYEE), and project membership. Evidence: ASG-03 and MEM-05 return 403 for an employee, and non-members get 403 or 401 (`TaskLifecycleIntegrationTest`).
7. **How did you test?** 60 automated tests (49 in Core and 11 in Notification, `mvn clean verify`, run in CI on every PR) plus 18 manual rows in `docs/test-plan.md`, each with an evidence file.
8. **Is it reproducible?** OPS-03: a fresh clone with the notification repo alongside and a `.env` from `.env.example` starts healthy and passes `scripts/e2e-kafka.sh`.
9. **Known limitations?** No outbox, so events are lost if Kafka is down at publish time, and the frontend shows a raw "Request failed (502)" when the Notification service is down.
10. **What next?** Transactional outbox, friendlier error handling in the UI, and a dead-letter topic. The consumer is already idempotent (processed_events).
11. **How does a manager add a new person, and what is the weakness?** The project page has a "Create a new member" form. It calls the public `/api/auth/register` (always creates an EMPLOYEE, a client cannot pick its own role) and then adds that user to the project. Only the form is manager-only, so the server does not check the caller is a manager. The fix is a manager-only endpoint that creates and adds in one call, with a test that an employee gets 403.
