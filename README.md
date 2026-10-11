# TaskFlow — Phase 1: Modular Monolith Skeleton

This is the Phase 1 foundation: a single Spring Boot application with three
bounded modules (`user`, `workspace`, `notification`), each with an enforced
public API and internal implementation. It runs and compiles as one
deployable, but is structured so any module can later be pulled into its
own service without rewriting the modules that depend on it.

## What's here

```
src/main/java/com/taskflow/
├── shared/
│   ├── events/          domain event records (cross-module contracts)
│   ├── eventbus/         EventPublisher — the extraction seam
│   ├── security/         JWT auth (JwtService, JwtAuthFilter, SecurityConfig)
│   └── web/               GlobalExceptionHandler
├── user/
│   ├── domain/ repository/ service/ web/   (internal — nobody outside imports these)
│   └── UserModuleApi.java                   (public contract)
├── workspace/                                (Project + Task, fused per design)
│   ├── project/ task/ service/ web/
│   └── WorkspaceModuleApi.java
└── notification/
    ├── domain/ repository/ service/ web/
    └── listener/DomainEventListener.java     (reacts to events — the only entry point)

src/test/java/com/taskflow/architecture/
└── ModuleBoundaryTest.java   ArchUnit — build fails if a module boundary is violated
```

## Why it's built this way

- **`EventPublisher`** is the single seam the whole extraction story depends
  on. Today it delegates to Spring's in-process event bus. When you extract
  `notification` into a real microservice, you add a `KafkaEventPublisher`
  implementing the same interface — no calling code changes.
- **`UserModuleApi` / `WorkspaceModuleApi`** are the only contracts other
  modules may depend on. `WorkspaceService` calling `UserModuleApi` is
  exactly what an OpenFeign client would look like after extraction.
- **Schemas are already separated** (`user_schema`, `workspace_schema`,
  `notification_schema`) with no cross-schema foreign keys — only IDs
  referenced by value. This is "database per service" discipline without
  paying for three separate Postgres instances yet.
- **`ModuleBoundaryTest`** makes the boundaries real, not aspirational — a
  teammate importing `com.taskflow.user.repository.UserRepository` from
  outside the `user` package breaks the build, not just a code review.

## Running it locally

Requires Java 17+ and Maven (or use your IDE's built-in Maven support —
VS Code with the Java Extension Pack will pick this up automatically).

```bash
mvn spring-boot:run
```

Runs on `http://localhost:8080` against an in-memory H2 database (no setup
required). H2 console at `/h2-console` (JDBC URL: `jdbc:h2:mem:taskflow`).

To run against real Postgres, set `SPRING_PROFILES_ACTIVE=prod` plus
`DATABASE_URL`, `DATABASE_USERNAME`, `DATABASE_PASSWORD`, `JWT_SECRET`.

**Note:** dependencies (Spring Boot, JJWT, ArchUnit, etc.) download from
Maven Central on first build — this wasn't verified to compile inside the
sandbox that generated it, since that environment can't reach Maven
Central. Run `mvn clean verify` locally before your first commit, per your
usual workflow — that will also run the ArchUnit boundary test.

**Database.** The schema comes from Flyway migrations in dev (H2), in the tests and on PostgreSQL.
Hibernate never creates tables. See `docs/database.md` for the rules and for running against PostgreSQL.

## Try it end-to-end

Every call after registration needs `-H "Authorization: Bearer <token>"`. Contracts: `docs/identity-api.md`,
`docs/workspace-api.md` and `docs/events.md`.

```bash
# Log in as the dev admin (created at startup in the dev profile)
curl -X POST localhost:8080/api/auth/login -H "Content-Type: application/json" \
  -d '{"email":"admin@taskflow.dev","password":"ChangeMe123!"}'        # token goes in $ADMIN

# Admin creates a manager. Public registration can only create employees.
curl -X POST localhost:8080/api/users -H "Authorization: Bearer $ADMIN" -H "Content-Type: application/json" \
  -d '{"email":"manager@taskflow.dev","password":"pass1234","fullName":"Manager One","role":"PROJECT_MANAGER"}'
curl -X POST localhost:8080/api/auth/login -H "Content-Type: application/json" \
  -d '{"email":"manager@taskflow.dev","password":"pass1234"}'          # token goes in $MANAGER

# An employee registers themselves (response has userId and token)
curl -X POST localhost:8080/api/auth/register -H "Content-Type: application/json" \
  -d '{"email":"emp@taskflow.dev","password":"pass1234","fullName":"Employee One"}'

# Manager: create a project (the caller becomes its manager), add the employee, create and assign a task
curl -X POST localhost:8080/api/projects -H "Authorization: Bearer $MANAGER" -H "Content-Type: application/json" \
  -d '{"name":"E-Commerce Website","description":"demo"}'
curl -X POST localhost:8080/api/projects/1/members/2 -H "Authorization: Bearer $MANAGER"
curl -X POST localhost:8080/api/tasks -H "Authorization: Bearer $MANAGER" -H "Content-Type: application/json" \
  -d '{"projectId":1,"title":"Build Login API","priority":"HIGH"}'
curl -X POST localhost:8080/api/tasks/1/assign/2 -H "Authorization: Bearer $MANAGER"

# Employee: start, then submit for review
curl -X POST localhost:8080/api/tasks/1/start -H "Authorization: Bearer $EMPLOYEE"
curl -X POST localhost:8080/api/tasks/1/submit -H "Authorization: Bearer $EMPLOYEE" -H "Content-Type: application/json" \
  -d '{"note":"ready for review"}'

# Manager: request changes (or approve)
curl -X POST localhost:8080/api/tasks/1/request-changes -H "Authorization: Bearer $MANAGER" -H "Content-Type: application/json" \
  -d '{"comment":"Add input validation"}'
curl -X POST localhost:8080/api/tasks/1/approve -H "Authorization: Bearer $MANAGER"

# Each person reads their own notifications
curl localhost:8080/api/notifications -H "Authorization: Bearer $EMPLOYEE"
curl localhost:8080/api/notifications -H "Authorization: Bearer $MANAGER"
```

## Proof the pieces work together

`TaskLifecycleIntegrationTest` runs through the real Spring context (real security filter chain,
real database, real event bus, no mocks). The main scenario: register a manager and an employee,
create a project, add the employee, create and assign a task, then start, submit, request changes,
resubmit and approve it. It asserts the status after each step, that the employee received the
"assigned", "changes requested" and "approved" notifications, that the manager received both
"submitted" notifications, and that the review history keeps both rounds. The other tests in the
class cover the rules: non-member assignment (400), wrong role or wrong person (403), invalid
transitions (409), missing review comment (400), member removal with open tasks (409), and
notification privacy (404 for someone else's notification).

`TaskStateMachineTest` is a plain unit test of the lifecycle rules, and `ModuleBoundaryTest`
(ArchUnit) fails the build if a module reaches into another module's internals.

```bash
mvn test -Dtest=TaskStateMachineTest            # lifecycle rules, no Spring
mvn test -Dtest=TaskLifecycleIntegrationTest    # modules cooperate, rules enforced
mvn test -Dtest=ModuleBoundaryTest              # boundaries hold
mvn clean verify                                # everything, gate for commits
```

## What is enforced

- **Membership**: a task can only be assigned to a member of its project. The manager is a member
  from creation. A member with unfinished tasks cannot be removed.
- **Ownership**: only the project manager manages a project; only the assignee starts or submits a
  task; reads are limited to project members. The caller always comes from the token.
- **Lifecycle**: status changes only through explicit commands (start, submit, approve,
  request-changes), enforced inside the `Task` entity and covered by `TaskStateMachineTest`.
- **Events**: four self-contained events (`TaskAssigned`, `TaskSubmitted`, `TaskChangesRequested`,
  `TaskCompleted`). The notification listener uses only what the event carries and runs after
  commit, so a notification failure cannot fail a task operation.
- **Errors**: one JSON shape, with 400/401/403/404/409 used consistently.

## Not yet built

- `KafkaEventPublisher`, the separate Notification service, ProcessedEvent (idempotency) table
- Docker Compose, Testcontainers cross-service test
- React UI
