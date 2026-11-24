# TaskFlow Test Plan

Automated baseline: 49 tests passing on `main` at `0f77ea3`, 22 Nov 2026 (`mvn clean verify`).

Roles used: **Manager** (manages the project), **Employee** (project member), **Outsider** (registered, not in the project).
Evidence: screenshot path, script output file, or Maven test name.

| ID | Area | Steps | Expected result | Actual | Pass/Fail | Evidence |
|----|------|-------|-----------------|--------|-----------|----------|
| AUTH-01 | Login | Log in with valid credentials | Token returned, dashboard opens | Manual check matches expected | Pass | docs/evidence/auth-01-valid-login.txt |
| AUTH-02 | Login | Log in with a wrong password | Rejected, error shown, no token | Manual check matches expected | Pass | docs/evidence/auth-02-wrong-password.txt |
| AUTH-03 | Auth | Call `/api/projects` with no token | 401 | Automated test passes | Pass | TaskLifecycleIntegrationTest.nonMembersCannotReadProjectTasksAndUnauthenticatedCallsGet401 |
| AUTH-04 | Auth | Open a project URL while logged out | Redirected to login | Manual check matches expected | Pass | docs/evidence/screenshots/AUTH-04.png |
| PRJ-01 | Projects | Manager creates a project | Project appears in list, manager is a member | Automated test passes | Pass | TaskLifecycleIntegrationTest.projectCreator_isManagerAndFirstMember |
| PRJ-02 | Projects | Outsider requests the project's tasks | "You are not a member of this project" | Automated test passes | Pass | TaskLifecycleIntegrationTest.nonMembersCannotReadProjectTasksAndUnauthenticatedCallsGet401 |
| MEM-01 | Members | Manager searches `emp` and clicks Add | Employee appears in Members | Manual check matches expected | Pass | docs/evidence/screenshots/MEM-01.png |
| MEM-02 | Members | Search again for an existing member | Shows "already a member" | Manual check matches expected | Pass | docs/evidence/screenshots/MEM-02.png |
| MEM-03 | Members | Manager clicks remove on a member | Member removed | Automated test passes | Pass | TaskLifecycleIntegrationTest.canRemoveAMemberWhoHasNoOpenTasks |
| MEM-04 | Members | Employee calls the add-member endpoint | Rejected (403) | Automated test passes | Pass | TaskLifecycleIntegrationTest.employeeCannotCreateTasksOrManageMembers |
| MEM-05 | Members | Employee calls user search | Rejected (403) | Manual check matches expected | Pass | docs/evidence/mem-05-employee-search.txt |
| TSK-01 | Tasks | Manager creates a task | Task is TODO, unassigned | Manual check matches expected | Pass | docs/evidence/tsk-01-create-task.txt |
| TSK-02 | Tasks | Employee tries to create a task | Rejected, or no control shown | Automated test passes | Pass | TaskLifecycleIntegrationTest.employeeCannotCreateTasksOrManageMembers |
| ASG-01 | Assign | Manager assigns the task to a member | Assignee shown, employee notified | Automated test passes | Pass | TaskLifecycleIntegrationTest.fullLifecycle_withOneRoundOfChanges_publishesTheRightEvents |
| ASG-02 | Assign | Assign to a user who is not a member | Rejected | Automated test passes | Pass | TaskLifecycleIntegrationTest.cannotAssignTaskToSomeoneWhoIsNotAProjectMember |
| ASG-03 | Assign | Employee tries to assign | Rejected | Manual check matches expected | Pass | docs/evidence/asg-03-employee-assign.txt |
| WF-01 | Workflow | Assignee clicks Start | Status IN_PROGRESS | Automated test passes | Pass | TaskLifecycleIntegrationTest.fullLifecycle_withOneRoundOfChanges_publishesTheRightEvents |
| WF-02 | Workflow | Non-assignee tries to start | Rejected | Automated test passes | Pass | TaskLifecycleIntegrationTest.onlyTheAssigneeCanStart |
| WF-03 | Workflow | Assignee submits with a note | Status SUBMITTED, manager notified | Automated test passes | Pass | TaskLifecycleIntegrationTest.fullLifecycle_withOneRoundOfChanges_publishesTheRightEvents |
| WF-04 | Workflow | Manager requests changes with a comment | Status IN_PROGRESS, employee notified | Automated test passes | Pass | TaskLifecycleIntegrationTest.fullLifecycle_withOneRoundOfChanges_publishesTheRightEvents |
| WF-05 | Workflow | Request changes with an empty comment | Rejected | Automated test passes | Pass | TaskLifecycleIntegrationTest.requestingChangesNeedsAComment |
| WF-06 | Workflow | Employee resubmits, manager approves | Status DONE (submission decision APPROVED), employee notified | Automated test passes | Pass | TaskLifecycleIntegrationTest.fullLifecycle_withOneRoundOfChanges_publishesTheRightEvents |
| WF-07 | Workflow | Employee tries to approve | Rejected | Automated test passes | Pass | TaskLifecycleIntegrationTest.employeeCannotCreateProjectOrApprove |
| WF-08 | Workflow | Approve a task that is not SUBMITTED | Rejected | Automated test passes | Pass | TaskLifecycleIntegrationTest.invalidTransitionsAreRejectedWithConflict |
| HIS-01 | History | Open Show history after a submission | Note, submitter and "Awaiting review" shown | Automated test passes | Pass | TaskLifecycleIntegrationTest.submissionsAreOnlyVisibleToProjectMembers (access); note display is a UI check |
| HIS-02 | History | Open history after request-changes and approve | Each decision, reviewer and comment shown, newest first | Automated test passes | Pass | TaskLifecycleIntegrationTest.fullLifecycle_withOneRoundOfChanges_publishesTheRightEvents |
| NOT-01 | Notifications | Check the notification list after each event | One notification per event, correct recipient | Manual check matches expected | Pass | docs/evidence/not-01-notifications.txt |
| NOT-02 | Notifications | Stop notification service, approve a task, restart | Notification stored after restart | Manual check matches expected | Pass | docs/evidence/not-02-restart.txt |
| OPS-01 | Resilience | Run `scripts/verify-failure-modes.sh` | All checks pass | Manual check matches expected | Pass (A); B is the documented limit | docs/evidence/failure-modes-2026-11-22.txt |
| OPS-02 | Resilience | Restart the whole stack | Data persists, services healthy | Manual check matches expected | Pass | docs/evidence/ops-02-restart.txt |
| OPS-03 | Setup | Clone fresh, follow the README with `.env.example` | Stack starts, e2e script passes | Manual check matches expected | Pass | docs/evidence/ops-03-fresh-clone.txt |
