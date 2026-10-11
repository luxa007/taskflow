CREATE INDEX idx_tasks_project_id ON workspace_schema.tasks (project_id);
CREATE INDEX idx_tasks_assigned_user_id ON workspace_schema.tasks (assigned_user_id);
CREATE INDEX idx_task_submissions_task_id ON workspace_schema.task_submissions (task_id);
CREATE INDEX idx_project_members_user_id ON workspace_schema.project_members (user_id);
