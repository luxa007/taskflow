# Browser verification log

Record what you did and saw. A page loading is not a pass.

Run 2026-10-25 against the dev profile with seeded data (`~/seed.sh`).

| # | Area | Action | Expected | Actual | Status |
|---|------|--------|----------|--------|--------|
| 1 | Session expiry | Signed in, set `taskflow.token` to `junk` in Application > Local Storage, waited 5s | Redirect to /login with "Session expired. Please sign in again." | Set token to junk in Console; next poll got 401 on GET /api/notifications; browser landed on /login, no expiry message shown | Partial |
| 2 | Admin | Signed in as admin | "Admin" link in nav | Link present in nav bar | Pass |
| 3 | Admin | Created a PROJECT_MANAGER (mgr2@test.dev) | Appears in the user list | "Created Mgr Two as PROJECT_MANAGER." shown, list went from 3 to 4 users, form cleared | Pass |
| 4 | Admin | Clicked own row's role dropdown | Role dropdown disabled | Reported as OK by tester | Pass |
| 5 | Admin | Changed Emp One to PROJECT_MANAGER, then back | Role updates both times, notice shown | Reported as OK by tester | Pass |
| 6 | Admin | Signed in as emp1, opened /admin | No nav link, page says "Admins only." | Nav had My tasks and Notifications only, page said "Admins only." | Pass |
| 7 | My tasks | Opened /tasks as emp1 | Assigned tasks listed, DONE last | TODO, IN_PROGRESS, SUBMITTED, then DONE last | Pass |
| 8 | My tasks | Clicked History on Done task and Rework task | Submission with decision and review time | Done task: APPROVED with review time. Rework task: CHANGES_REQUESTED with comment "please add tests" | Pass |
| 9 | My tasks | Started a task via API while /tasks was open | Card changes status within 5s, no refresh | Live update test card changed TODO to IN_PROGRESS on its own | Pass |

## Findings
- The project page does not show the reviewer's comment on a task with changes requested; it is only visible in History on My tasks.
- Backend 403 for a non-admin on `GET /api/users` and the refusal of an admin changing their own role were not exercised from the terminal in this run.
- Expired session redirects to /login correctly, but the "Session expired" message is not shown on the login page.
