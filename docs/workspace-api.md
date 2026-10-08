# Workspace module: API, permissions and events

Owner: Member 2. All endpoints require `Authorization: Bearer <JWT>`. The caller's identity
comes from the token; request bodies never carry the caller's ID.

## Permission rules

| Rule | Who |
|---|---|
| Create a project | `PROJECT_MANAGER` or `ADMIN`. The caller becomes the project's manager and first member. |
| Manage a project (update, add/remove members, create tasks, assign, approve, request changes) | The project's manager, or an `ADMIN` |
| Read a project, its tasks and submissions | Members of that project (or an `ADMIN`) |
| Start or submit a task | Only the task's assignee |
| Assign a task | The assignee must be a member of the project |
| Remove a member | Not the manager. Not while the member has unfinished tasks. |

## Endpoints

| Method and path | Role | Result |
|---|---|---|
| `POST /api/projects` | manager/admin | 201 project |
| `GET /api/projects` | any | projects the caller belongs to |
| `GET /api/projects/{id}` | member | project |
| `PUT /api/projects/{id}` | project manager | project (name, description, dates, status) |
| `POST /api/projects/{id}/members/{userId}` | project manager | project |
| `DELETE /api/projects/{id}/members/{userId}` | project manager | project |
| `POST /api/tasks` | project manager | 201 task (`projectId`, `title`, optional `description`, `priority`, `dueDate`) |
| `GET /api/tasks?projectId=` | member | tasks of the project |
| `GET /api/tasks/mine` | any | tasks assigned to the caller |
| `GET /api/tasks/{id}` | member | task |
| `GET /api/tasks/{id}/submissions` | member | submission and review history, newest first |
| `POST /api/tasks/{id}/assign/{userId}` | project manager | task |
| `POST /api/tasks/{id}/start` | assignee | TODO to IN_PROGRESS |
| `POST /api/tasks/{id}/submit` | assignee | to SUBMITTED. Optional body `{ "note": "..." }` |
| `POST /api/tasks/{id}/approve` | project manager | SUBMITTED to DONE |
| `POST /api/tasks/{id}/request-changes` | project manager | SUBMITTED to IN_PROGRESS. Body `{ "comment": "..." }` is required |

Error codes: 400 invalid input or non-member assignee, 401 no or bad token, 403 not allowed,
404 not found, 409 invalid state transition or conflicting change.
Error body: `{ "error": "...", "fields": { ... }, "timestamp": "..." }`.

## Task lifecycle

```
TODO -> IN_PROGRESS -> SUBMITTED -> DONE (approved)
 |                         |
 +---- (submit) -----------+-> IN_PROGRESS (changes requested)
```

A task can be submitted directly from TODO. A SUBMITTED or DONE task cannot be reassigned.
Each submission is kept as a `TaskSubmission` row with the manager's decision and comment, so a
task that bounces back keeps its full review history.

## Events published (contract with the Notification side)

Every event carries `eventId` (UUID), `occurredAt`, `taskId`, `taskTitle`, `recipientUserId`,
`actorUserId`. Core chooses the recipient. No event is published when the recipient is the actor.

| Event | Published when | Recipient | Extra field |
|---|---|---|---|
| `TaskAssignedEvent` | manager assigns | the assignee | |
| `TaskSubmittedEvent` | assignee submits | the project manager | |
| `TaskChangesRequestedEvent` | manager requests changes | the assignee | `reviewComment` |
| `TaskCompletedEvent` | manager approves | the assignee | |

Events are published inside the service transaction. In the monolith the notification listener
runs after commit. The Kafka publisher must also publish only after commit.
