# TaskFlow Test Plan

Roles used: **Manager** (manages the project), **Employee** (project member), **Outsider** (registered, not in the project).
Evidence: screenshot path, script output file, or Maven test name.

| ID | Area | Steps | Expected result | Actual | Pass/Fail | Evidence |
|----|------|-------|-----------------|--------|-----------|----------|
| AUTH-01 | Login | Log in with valid credentials | Token returned, dashboard opens | | | |
| AUTH-02 | Login | Log in with a wrong password | Rejected, error shown, no token | | | |
| AUTH-03 | Auth | Call `/api/projects` with no token | 401 | | | |
| AUTH-04 | Auth | Open a project URL while logged out | Redirected to login | | | |
| PRJ-01 | Projects | Manager creates a project | Project appears in list, manager is a member | | | |
| PRJ-02 | Projects | Outsider requests the project's tasks | "You are not a member of this project" | | | |
| MEM-01 | Members | Manager searches `emp` and clicks Add | Employee appears in Members | | | |
| MEM-02 | Members | Search again for an existing member | Shows "already a member" | | | |
| MEM-03 | Members | Manager clicks remove on a member | Member removed | | | |
| MEM-04 | Members | Employee calls the add-member endpoint | Rejected (403) | | | |
| MEM-05 | Members | Employee calls user search | Rejected (403) | | | |
| TSK-01 | Tasks | Manager creates a task | Task is TODO, unassigned | | | |
| TSK-02 | Tasks | Employee tries to create a task | Rejected, or no control shown | | | |
| ASG-01 | Assign | Manager assigns the task to a member | Assignee shown, employee notified | | | |
| ASG-02 | Assign | Assign to a user who is not a member | Rejected | | | |
| ASG-03 | Assign | Employee tries to assign | Rejected | | | |
| WF-01 | Workflow | Assignee clicks Start | Status IN_PROGRESS | | | |
| WF-02 | Workflow | Non-assignee tries to start | Rejected | | | |
| WF-03 | Workflow | Assignee submits with a note | Status SUBMITTED, manager notified | | | |
| WF-04 | Workflow | Manager requests changes with a comment | Status IN_PROGRESS, employee notified | | | |
| WF-05 | Workflow | Request changes with an empty comment | Rejected | | | |
| WF-06 | Workflow | Employee resubmits, manager approves | Status APPROVED, employee notified | | | |
| WF-07 | Workflow | Employee tries to approve | Rejected | | | |
| WF-08 | Workflow | Approve a task that is not SUBMITTED | Rejected | | | |
| HIS-01 | History | Open Show history after a submission | Note, submitter and "Awaiting review" shown | | | |
| HIS-02 | History | Open history after request-changes and approve | Each decision, reviewer and comment shown, newest first | | | |
| NOT-01 | Notifications | Check the notification list after each event | One notification per event, correct recipient | | | |
| NOT-02 | Notifications | Stop notification service, approve a task, restart | Notification stored after restart | | | |
| OPS-01 | Resilience | Run `scripts/verify-failure-modes.sh` | All checks pass | | | |
| OPS-02 | Resilience | Restart the whole stack | Data persists, services healthy | | | |
| OPS-03 | Setup | Clone fresh, follow the README with `.env.example` | Stack starts, e2e script passes | | | |
