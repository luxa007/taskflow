# Identity module: API, rules and token contract

Owner: Core Director (Identity and Workspace are built together). Base path `/api`. Errors use the
shared shape `{ "error": "...", "fields": { ... }, "timestamp": "..." }`.

## Rules

| Rule | Detail |
|---|---|
| Public registration | Always creates an `EMPLOYEE`. The request has no role field; a `role` sent anyway is ignored. |
| Privileged accounts | Only an `ADMIN` creates `PROJECT_MANAGER` or `ADMIN` accounts (`POST /api/users`). |
| First admin | Created at startup from `TASKFLOW_ADMIN_EMAIL`, `TASKFLOW_ADMIN_PASSWORD` (optional `TASKFLOW_ADMIN_FULL_NAME`). Nothing is created if they are unset. The `dev` profile defines `admin@taskflow.dev` / `ChangeMe123!` for local use only. |
| Email | Stored trimmed and lower-case; unique, case-insensitively. |
| Password | 8 to 72 characters. Stored as a BCrypt hash, never returned. |
| Login errors | One generic message (`Invalid email or password`) whether the email or the password was wrong. |
| Role changes | An admin cannot change their own role. Existing tokens keep the old role until they expire (24 hours). |

## Endpoints

| Method and path | Who | Result |
|---|---|---|
| `POST /api/auth/register` | public | 201 `{ token, userId, role }`. Body `{ email, password, fullName }`. 409 if the email exists. |
| `POST /api/auth/login` | public | 200 `{ token, userId, role }`. 401 on bad credentials. |
| `GET /api/users/me` | any signed-in user | 200 the caller's profile |
| `GET /api/users/names?ids=1,2,3` | any signed-in user | 200 `[{ id, fullName }]`. Names only, no emails. At most 100 IDs. |
| `GET /api/users/search?q=text` | manager, admin | 200 up to 10 matches on email or name. `q` needs at least 2 characters. |
| `GET /api/users` | admin | 200 all users |
| `GET /api/users/{id}` | admin | 200 one user |
| `POST /api/users` | admin | 201 user. Body `{ email, password, fullName, role }` |
| `PATCH /api/users/{id}/role` | admin | 200 user. Body `{ role }` |

A user in a response is `{ id, email, fullName, role, createdAt }`.

## Token contract (JWT)

- Algorithm HS256, signed with the secret in `JWT_SECRET` (environment variable, never committed).
- Subject: the user's email. Claims: `userId` (number) and `role` (`ADMIN`, `PROJECT_MANAGER`, `EMPLOYEE`).
- Expiry: 24 hours. No refresh tokens.
- Sent as `Authorization: Bearer <token>`. A missing, malformed, expired or wrongly signed token gives 401.
- Spring authorities use the `ROLE_` prefix, applied by the JWT filter.
- Known limitation: a service that holds the shared secret (such as Notification) could sign tokens.
  A public-key setup is the upgrade path.

## Example

```
curl -X POST localhost:8080/api/auth/login -H "Content-Type: application/json" \
  -d '{"email":"admin@taskflow.dev","password":"ChangeMe123!"}'

curl localhost:8080/api/users/me -H "Authorization: Bearer TOKEN-FROM-LOGIN"
```

## Interface for other modules

`UserModuleApi` (the only thing Workspace may use): `userExists(id)`, `findUserSummary(id)`,
`findDisplayNames(ids)`.
