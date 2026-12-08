# TaskFlow Kafka Explanation

## Concepts in one line each
- **Kafka:** a durable, ordered event log that services write to and read from.
- **Producer:** writes records. Ours: Core's `KafkaEventPublisher`.
- **Consumer:** reads records. Ours: Notification's `TaskEventConsumer`.
- **Topic:** a named log. Ours: `taskflow.task-events` (1 partition, 1 replica).
- **Event:** a fact that happened, here "task assigned". Immutable JSON.
- **Why Kafka for us:** Core publishes and moves on; Kafka holds events until Notification reads them.

## One real event: task assigned
1. `WorkspaceService` saves the task, then calls `eventPublisher.publish(TaskAssignedEvent.of(taskId, title, assigneeId, actorId))`. Only when assignee is not the actor.
2. `TaskAssignedEvent` (record, implements `DomainEvent`): eventId (UUID), occurredAt, taskId, taskTitle, recipientUserId, actorUserId.
3. `KafkaEventPublisher.publish`: serialises to JSON, builds ProducerRecord(topic `taskflow.task-events`, key = taskId, value = JSON), headers `eventType` (class simple name) and `schemaVersion` = 1.
4. If inside a transaction it registers `afterCommit()` so the send happens only after the DB commit. A rolled-back task sends nothing.
5. `kafka.send(record)` is asynchronous. Exceptions are caught and logged; `whenComplete` logs delivery failures. Producer timeouts (`application-kafka.yml`): max.block 3 s, request 3 s, delivery 6 s.
6. Kafka stores the record. Key = taskId means all events of one task go to the same partition, in order.
7. `TaskEventConsumer.onMessage` (`@KafkaListener`, group `notification-service`, auto-offset-reset earliest) reads it, parses JSON into `TaskEvent`, validates eventId, taskId, recipientUserId, maps eventType to message text with `NotificationMessages.forEvent`.
8. `NotificationService.recordEvent` in ONE transaction: if eventId already in `processed_events`, return false (duplicate ignored); else insert processed_events row and the notification.
9. The browser reads notifications from the Notification REST API (polled every 5 s).

## Simple explanation
Core says "this happened" and drops a note in Kafka. It does not wait. Notification picks notes up whenever it can and turns each into a notification for the right user. If the same note arrives twice, it recognises the id and ignores the copy.

## Viva-grade answer
"Core publishes domain events to the `taskflow.task-events` topic after the database transaction commits, keyed by taskId with eventType and schemaVersion headers. Notification consumes them in consumer group `notification-service`. Kafka delivery is at-least-once, so the consumer is idempotent: `processed_events` has eventId as primary key and is written in the same transaction as the notification, giving effectively-once processing. Core never waits for or depends on delivery: the send is asynchronous with bounded timeouts and failures are only logged. The accepted trade-off is that without a transactional outbox, an event is lost if Kafka is down at publish time."

## Questions from the brief
- **Notification unavailable?** Events stay in Kafka; consumer resumes from its committed offset. Team evidence: not-02-restart.txt.
- **Kafka unavailable?** Core succeeds; send fails after about 6 s; ERROR logged with key; event lost. Team evidence: failure-modes-2026-11-22.txt (B).
- **Duplicates?** Handled in code (eventId PK, same transaction, race handled by catching DataIntegrityViolationException). Test coverage: grep test names tonight.
- **Core independent of delivery?** async send, after-commit registration, exception swallowing with logging, short timeouts.
- **Bad messages?** Malformed JSON, missing fields, unknown types are logged and skipped without crashing the consumer.
- **Consumer DB failure?** Exception rethrown; DefaultErrorHandler retries 10 x 2 s; then skipped (no dead-letter topic).

## Live commands
```
docker compose exec kafka /opt/kafka/bin/kafka-console-consumer.sh --bootstrap-server localhost:9092 --topic taskflow.task-events --from-beginning --property print.key=true --property print.headers=true --max-messages 3
docker compose logs --tail=20 notification-service | grep -E "Stored|Duplicate"
```
