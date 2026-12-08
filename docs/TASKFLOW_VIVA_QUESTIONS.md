# TaskFlow Viva Questions (30)
Format: Q / Technical / Say it / Follow-up / Source. Verify source names with `grep -rl` before quoting them.

## A. Purpose and requirements
1. **What problem does TaskFlow solve?** Technical: coordinates projects, membership, task assignment, submission/review and notifications. Say: "It replaces ad-hoc task chasing with a managed workflow and automatic notifications." Follow-up: why not just use Trello? Source: docs/workspace-api.md.
2. **Who are the users?** Technical: ADMIN, PROJECT_MANAGER, EMPLOYEE roles plus project membership. Say: "Admins manage users, managers run projects, employees do tasks." Follow-up: how are roles enforced? Source: UserController, SecurityConfig.
3. **Which requirement drove the architecture?** Technical: notifications must not slow or break task operations. Say: "That is why notification is asynchronous and separate." Follow-up: what else could have been separate? Source: docs/architecture-decisions.md.

## B. Architecture
4. **Why a modular monolith?** Say: "Users, projects and tasks change together in transactions; we only extracted what benefits from independence." Follow-up: what proves the modules are separate? Source: ModuleBoundaryTest.
5. **Why is Notification a microservice?** Say: "Async by nature, own failure domain, own database." Follow-up: what did extraction cost? Source: docker-compose.yml, commit #28.
6. **Why no API gateway or Eureka?** Say: "Two services at fixed addresses; nginx gives a single origin; adding a gateway or discovery would add components without a requirement." Follow-up: isn't nginx a gateway? "It routes by path only; no auth, aggregation or discovery." Source: frontend/nginx.conf.
7. **How does the frontend talk to both services?** Say: "Same origin through nginx path rules: /api/notifications to Notification, the rest to Core." Follow-up: why not CORS? Source: nginx.conf.

## C. Spring Boot and REST
8. **How is the Core layered?** Technical: controllers, services, repositories, entities, DTOs under workspace and user packages. Say: "Controller to service to repository, business rules in services." Follow-up: where is the task state machine? Source: WorkspaceService, TaskStateMachineTest.
9. **How do profiles work here?** Technical: `prod,kafka` profiles in compose; `kafka` enables the publisher; H2 only in dev. Say: "Profiles switch transport and database." Follow-up: what does ProdProfileConfigTest guard? Source: application-kafka.yml.
10. **How do you handle errors?** Technical: confirm with `grep -rl ControllerAdvice src/main`. Say: state only what you verify. Follow-up: what does a client see on 403/401? Source: verify tonight.

## D. Identity and JWT
11. **How does authentication work?** Technical: login returns a JWT signed with HMAC secret; filter validates on each request; /api/auth/** and health are public. Say: "Stateless JWT; no session." Follow-up: token lifetime? 24 h per decisions doc. Source: SecurityConfig.
12. **How does Notification trust Core's token?** Technical: same JWT_SECRET, no call between services. Say: "Shared symmetric secret; production would use asymmetric keys." Follow-up: what if the secret leaks? Anyone can mint tokens. Source: application.yml (Notification), decision #11.
13. **Weakness in adding members?** Technical: the form uses public register, forcing EMPLOYEE; server does not check caller is a manager. Say: "Known gap; fix is a manager-only create-and-add endpoint with a 403 test." Follow-up: can a user choose ADMIN? No, role forced. Source: docs/viva-prep.md #11.

## E. Workspace
14. **How is access to a project controlled?** Technical: membership and manager checks in services; employees get 403 on manager actions (ASG-03, MEM-05). Say: "Rules live server side, not in the UI." Follow-up: evidence? Source: TaskLifecycleIntegrationTest, docs/test-plan.md.
15. **What is the task lifecycle?** Technical: assigned, started, submitted, changes requested, completed; each notable change publishes an event. Say: describe exactly as in your UI. Follow-up: who is notified at each step? Source: TaskStateMachineTest, shared/events/*.
16. **Why not notify yourself?** Technical: publish skipped when actor equals recipient. Say: "Avoids useless self-notifications." Follow-up: demo implication? Assign to another user. Source: WorkspaceService.

## F. Microservices
17. **Monolith vs microservices?** Say: "One deployable with internal modules versus independently deployable services owning their data." Follow-up: which are we? Hybrid. Source: architecture-decisions.md.
18. **How do you prevent coupling?** Say: "Self-contained events, no shared DB or shared code, contract samples tested in both repos." Follow-up: what if the event shape changes? schemaVersion header. Source: events.md, EventContractTest, EventSamplesTest.
19. **What breaks when Notification is down?** Say: "Nothing in Core; users cannot read notifications; Kafka holds events." Follow-up: evidence? Source: not-02-restart.txt.

## G. Kafka
20. **Explain the event flow.** Say: see TASKFLOW_KAFKA_EXPLANATION.md viva answer. Follow-up: why key by taskId? Per-task ordering. Source: KafkaEventPublisher.
21. **Delivery guarantee?** Say: "At-least-once, made effectively-once by an idempotent consumer." Follow-up: why not exactly-once? Cross-system transactions add complexity; dedupe is simpler. Source: DomainEvent comment, NotificationService.
22. **Why publish after commit?** Say: "A rolled-back change must not produce an event." Follow-up: what does it risk? Crash between commit and send loses the event; outbox fixes it. Source: KafkaEventPublisher.afterCommit.
23. **What if Kafka is down?** Say: "Core still succeeds, send times out in about 6 s, error is logged, that event is lost. Fix: transactional outbox." Follow-up: why accept it? Availability of Core over guaranteed notification. Source: application-kafka.yml, failure-modes evidence.
24. **What if the consumer fails repeatedly?** Say: "Retry every 2 s up to 10 times, then log and skip. Dead-letter topic is the next step." Follow-up: bad JSON? Skipped without crashing. Source: KafkaConfig, TaskEventConsumer.

## H. Database
25. **Database design?** Technical: Core Postgres with Flyway migrations, schema per module, no cross-schema FKs; Notification Postgres with notifications and processed_events. Say: "Each service owns its data; modules refer by ID." Follow-up: why Flyway with ddl-auto validate? Source: docs/database.md, V2 migration.
26. **Why processed_events?** Say: "Primary key on eventId makes a duplicate impossible to store; written in the same transaction." Follow-up: cleanup? Not implemented; job proposed. Source: ProcessedEvent, NotificationService.

## I. Testing and failure handling
27. **How did you test?** Say: "Unit, contract, Testcontainers integration with real Kafka and Postgres, architecture test, e2e script, failure-mode script, manual test plan with evidence." Quote counts only after tonight's run. Follow-up: how do you know Kafka really works? e2e and KafkaLifecycleIntegrationTest. Source: docs/test-plan.md.
28. **Invalid JWT?** Say only what you demonstrated with curl tonight. Follow-up: expired token? UI shows "session expired" after 401 (commit #23). Source: SecurityConfig.

## J. Limitations and future
29. **Biggest weaknesses?** Say: no outbox, no dead-letter topic, shared symmetric secret, single partition, open registration, raw 502 in UI. Follow-up: which first? Outbox. Source: architecture-decisions.md known limits.
30. **How would you scale it?** Say: "Partitions and more consumers; outbox; asymmetric JWT; extract Identity if load demands; gateway if edge concerns appear." Follow-up: how keep ordering? Key by taskId. Source: decisions #10.
