package com.taskflow.workspace;

import com.taskflow.shared.errors.ConflictException;
import com.taskflow.workspace.task.domain.Task;
import com.taskflow.workspace.task.domain.TaskPriority;
import com.taskflow.workspace.task.domain.TaskStatus;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Pure unit tests (no Spring): the task lifecycle rules live in the Task entity. */
class TaskStateMachineTest {

    private Task newTask() {
        return new Task(1L, "Build Login API", "desc", TaskPriority.HIGH, null);
    }

    @Test
    void newTaskStartsAsTodo() {
        assertThat(newTask().getStatus()).isEqualTo(TaskStatus.TODO);
    }

    @Test
    void happyPath_includingOneRoundOfChangesRequested() {
        Task task = newTask();
        task.assign(2L);

        task.start();
        assertThat(task.getStatus()).isEqualTo(TaskStatus.IN_PROGRESS);

        task.submit();
        assertThat(task.getStatus()).isEqualTo(TaskStatus.SUBMITTED);

        task.requestChanges();
        assertThat(task.getStatus()).isEqualTo(TaskStatus.IN_PROGRESS);

        task.submit();
        task.approve();
        assertThat(task.getStatus()).isEqualTo(TaskStatus.DONE);
    }

    @Test
    void canSubmitDirectlyFromTodo() {
        Task task = newTask();
        task.submit();
        assertThat(task.getStatus()).isEqualTo(TaskStatus.SUBMITTED);
    }

    @Test
    void cannotApproveOrRequestChangesUnlessSubmitted() {
        assertThatThrownBy(() -> newTask().approve()).isInstanceOf(ConflictException.class);
        assertThatThrownBy(() -> newTask().requestChanges()).isInstanceOf(ConflictException.class);
    }

    @Test
    void cannotStartTwice() {
        Task task = newTask();
        task.start();
        assertThatThrownBy(task::start).isInstanceOf(ConflictException.class);
    }

    @Test
    void cannotSubmitOnceDone() {
        Task task = newTask();
        task.submit();
        task.approve();
        assertThatThrownBy(task::submit).isInstanceOf(ConflictException.class);
    }

    @Test
    void cannotReassignWhileSubmittedOrDone() {
        Task task = newTask();
        task.assign(2L);
        task.submit();
        assertThatThrownBy(() -> task.assign(3L)).isInstanceOf(ConflictException.class);

        task.approve();
        assertThatThrownBy(() -> task.assign(3L)).isInstanceOf(ConflictException.class);
    }

    @Test
    void canReassignWhileTodoOrInProgress() {
        Task task = newTask();
        task.assign(2L);
        task.start();
        task.assign(3L);
        assertThat(task.isAssignedTo(3L)).isTrue();
        assertThat(task.isAssignedTo(2L)).isFalse();
    }
}
