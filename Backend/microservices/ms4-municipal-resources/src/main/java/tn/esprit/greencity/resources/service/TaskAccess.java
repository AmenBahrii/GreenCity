package tn.esprit.greencity.resources.service;

import org.springframework.stereotype.Component;
import tn.esprit.greencity.resources.client.TaskClient;
import tn.esprit.greencity.resources.client.TaskClient.TaskDto;
import tn.esprit.greencity.resources.exception.BadRequestException;
import tn.esprit.greencity.resources.exception.ConflictException;
import tn.esprit.greencity.resources.security.CurrentUser;
import tn.esprit.greencity.resources.security.CurrentUser.Identity;
import tn.esprit.greencity.resources.security.CurrentUser.Role;

/** Which city's resources the caller may see or use. For a task, MS3 decides whether it is the caller's. */
@Component
public class TaskAccess {

    private final TaskClient taskClient;
    private final CurrentUser currentUser;

    public TaskAccess(TaskClient taskClient, CurrentUser currentUser) {
        this.taskClient = taskClient;
        this.currentUser = currentUser;
    }

    /** An administrator's own city; for an employee, the city of the task they are assigned to. */
    public Long requireCity(Long taskId) {
        Identity user = currentUser.requireRole(Role.ADMIN, Role.EMPLOYEE);
        return user.isAdmin() ? user.requireCity() : ownTask(taskId).cityId();
    }

    public Long requireCityOfRunningTask(Long taskId) {
        TaskDto task = ownTask(taskId);
        if (!"IN_PROGRESS".equals(task.status())) {
            throw new ConflictException("Material can only be taken while the task is in progress (current: "
                    + task.status() + ")");
        }
        return task.cityId();
    }

    private TaskDto ownTask(Long taskId) {
        if (taskId == null) {
            throw new BadRequestException("Say which of your tasks this is for (taskId)");
        }
        return taskClient.getTask(taskId);
    }
}
