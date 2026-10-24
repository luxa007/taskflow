# Browser verification log

Record what you did and saw. A page loading is not a pass.

| # | Area | Action | Expected | Actual | Status |
|---|------|--------|----------|--------|--------|
| 1 | Session expiry | Signed in, set `taskflow.token` to `junk` in Application > Local Storage, waited 5s | Redirect to /login with "Session expired. Please sign in again." | | |
| 2 | Admin | Signed in as admin | "Admin" link in nav | | |
| 3 | Admin | Created a PROJECT_MANAGER (mgr1@test.dev) | Appears in the user list | | |
| 4 | Admin | Looked at own row | Role dropdown disabled | | |
| 5 | Admin | Changed Emp One to PROJECT_MANAGER, then back | Role updates both times, notice shown | | |
| 6 | Admin | Signed in as emp1, opened /admin | No nav link, page says "Admins only." | | |
| 7 | My tasks | Opened /tasks as emp1 | Assigned tasks listed, DONE last | | |
| 8 | My tasks | Clicked History on a reviewed task | Submission with decision and review time | | |
| 9 | My tasks | Admin assigned a new task, page left open | New task appears within 5s, no refresh | | |
