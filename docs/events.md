# Kafka event contract (Core to Notification)

Owner of the master copy: Core (this repository). The Notification service keeps its own copy of
the sample files and the four event classes. Both sides test against the same sample JSON, so a
change on one side that the other has not adopted fails a build.

## Transport

| Item | Value |
|---|---|
| Topic | `taskflow.task-events` (one topic, one partition for the MVP) |
| Message key | `taskId` (keeps one task's events in order) |
| Value | JSON, UTF-8 |
| Headers | `eventType` (for example `TaskAssignedEvent`) and `schemaVersion` (`1`) |
| Consumer group | `notification-service` |

## Events

Every event has `eventId` (UUID), `occurredAt` (ISO-8601 UTC), `taskId`, `taskTitle`,
`recipientUserId` and `actorUserId`. `TaskChangesRequestedEvent` also has `reviewComment`.

| Event | Recipient | Sample |
|---|---|---|
| `TaskAssignedEvent` | the assignee | `docs/events/samples/TaskAssignedEvent.json` |
| `TaskSubmittedEvent` | the project manager | `docs/events/samples/TaskSubmittedEvent.json` |
| `TaskChangesRequestedEvent` | the assignee | `docs/events/samples/TaskChangesRequestedEvent.json` |
| `TaskCompletedEvent` | the assignee | `docs/events/samples/TaskCompletedEvent.json` |

Core chooses the recipient. Notification never works it out from project membership and never
calls Core. No event is sent when the recipient is the person who triggered it.

## Rules for the consumer

1. Treat `eventId` as the idempotency key: store it with a unique constraint in the same database
   transaction as the notification. A repeated event creates nothing.
2. A malformed or unknown event is logged and skipped. It must never crash the consumer.
3. Ignore unknown extra fields, so an additive change does not break you.
4. Do not mark an event as processed before the notification write has committed.

## Changing the contract

Adding an optional field: update the samples and this file, tell the group. Renaming, removing or
retyping a field, or changing the topic, key or headers: follow the contract change process in the
Integration Rulebook (48 hours notice, written acknowledgement from the Notification side).

## Checking your side

Core runs `EventContractTest` (`mvn test -Dtest=EventContractTest`). The Notification service
should copy `docs/events/samples/` into its own repository and run a test that parses each file
into its event class and checks every field. When the samples change, copy them again.
