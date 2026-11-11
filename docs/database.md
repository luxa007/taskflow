# Database and migrations

Schema changes are made only through Flyway migrations in `src/main/resources/db/migration/`.
Hibernate never creates or alters tables: dev and the tests run the same migrations on H2, and the
`prod` profile runs them on PostgreSQL and then has Hibernate validate the entities against the result.

## Layout

| Folder | Runs on | Contains |
|---|---|---|
| `db/migration/common/` | H2 and PostgreSQL | All tables. Portable SQL only. |
| `db/migration/postgresql/` | PostgreSQL only | Indexes. (`CREATE INDEX` is written differently on the two databases.) |

## Version ranges

| Range | Owner module | Current files |
|---|---|---|
| `V1` to `V9` | Core baseline | `V1__create_schemas.sql` |
| `V10` to `V19` | Identity | `V10__create_users.sql` |
| `V20` to `V29` | Workspace | `V20` projects and members, `V21` tasks, `V22` task submissions, `V25` indexes (PostgreSQL) |
| `V90` to `V99` | In-process Notification (temporary) | `V90` notifications, `V91` index (PostgreSQL) |

The Notification service has its own repository, its own database and its own sequence, starting at `V1`.
When the in-process Notification module is removed from Core, add a migration that drops `notification_schema`.

## Rules

1. **Never edit a migration that has been merged.** Add a new one with the next free number in your range.
2. One purpose per file. Name it like `V23__add_task_labels.sql`.
3. No foreign key ever crosses a schema. Refer to another module's records by ID only.
4. A change to an entity includes its migration in the same pull request. The tests fail otherwise.
5. Keep SQL in `common/` portable (standard types and constraints). If something only works on one
   database, put it in that database's folder.
6. `spring.flyway.out-of-order` is on, because three owners add migrations in separate ranges and a
   lower number can arrive after a higher one.

## Adding a migration

1. Create the file in `common/` (or `postgresql/`) with the next free number in your range.
2. Change the entity to match. Column names are the field names in snake_case.
3. Run `mvn clean verify`. The tests run on the migrated schema.
4. If Docker is running, `PostgresMigrationIntegrationTest` also runs the whole thing on real PostgreSQL.

## Running the app on PostgreSQL

```
docker run --name taskflow-pg -e POSTGRES_PASSWORD=taskflow -e POSTGRES_DB=taskflow -p 5432:5432 -d postgres:16-alpine

SPRING_PROFILES_ACTIVE=prod \
DATABASE_URL=jdbc:postgresql://localhost:5432/taskflow \
DATABASE_USERNAME=postgres \
DATABASE_PASSWORD=taskflow \
JWT_SECRET=a-long-random-secret-of-at-least-32-characters \
TASKFLOW_BOOTSTRAP_ADMIN_EMAIL=admin@taskflow.dev \
TASKFLOW_BOOTSTRAP_ADMIN_PASSWORD=ChangeMe123! \
mvn spring-boot:run
```

Those values are for local use only. To start from an empty database again:
`docker rm -f taskflow-pg` and run the first command again.

## Resetting the dev database

Dev uses an in-memory H2 database. Stopping the app wipes it, and the migrations rebuild it on the next start.
