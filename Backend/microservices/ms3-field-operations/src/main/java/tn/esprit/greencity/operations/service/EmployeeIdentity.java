package tn.esprit.greencity.operations.service;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.stereotype.Component;
import tn.esprit.greencity.operations.client.HrClient;
import tn.esprit.greencity.operations.security.CurrentUser;
import tn.esprit.greencity.operations.security.CurrentUser.Role;

/** Which MS2 employee is signed in. The link never changes, so it is asked once and then remembered. */
@Component
public class EmployeeIdentity {

    private final Map<String, Long> employeeIds = new ConcurrentHashMap<>();
    private final HrClient hrClient;
    private final CurrentUser currentUser;

    public EmployeeIdentity(HrClient hrClient, CurrentUser currentUser) {
        this.hrClient = hrClient;
        this.currentUser = currentUser;
    }

    public Long requireEmployeeId() {
        String userId = currentUser.requireRole(Role.EMPLOYEE).userId();
        return employeeIds.computeIfAbsent(userId, id -> hrClient.getMe().id());
    }
}
