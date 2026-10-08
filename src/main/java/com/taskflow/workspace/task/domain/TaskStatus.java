package com.taskflow.workspace.task.domain;

/**
 * TODO -> IN_PROGRESS -> SUBMITTED -> DONE, or SUBMITTED -> IN_PROGRESS when changes are requested.
 * A task may also be submitted straight from TODO.
 */
public enum TaskStatus {
    TODO, IN_PROGRESS, SUBMITTED, DONE
}
