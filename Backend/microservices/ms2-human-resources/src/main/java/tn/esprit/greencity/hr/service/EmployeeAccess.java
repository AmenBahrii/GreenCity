package tn.esprit.greencity.hr.service;

import org.springframework.stereotype.Component;
import tn.esprit.greencity.hr.entity.Employee;
import tn.esprit.greencity.hr.exception.ForbiddenException;
import tn.esprit.greencity.hr.exception.ResourceNotFoundException;
import tn.esprit.greencity.hr.repository.EmployeeRepository;
import tn.esprit.greencity.hr.security.CurrentUser;
import tn.esprit.greencity.hr.security.CurrentUser.Role;

/** Finds an employee the caller may act for. */
@Component
public class EmployeeAccess {

    private final EmployeeRepository employees;
    private final CurrentUser currentUser;

    public EmployeeAccess(EmployeeRepository employees, CurrentUser currentUser) {
        this.employees = employees;
        this.currentUser = currentUser;
    }

    /** On the first sign-in, links the account to the employee registered with the same verified email. */
    public Employee requireMe() {
        String userId = currentUser.requireRole(Role.EMPLOYEE).userId();
        Employee employee = employees.findByKeycloakUserId(userId)
                .or(() -> currentUser.verifiedEmail()
                        .flatMap(employees::findByEmailIgnoreCase)
                        .filter(found -> found.getKeycloakUserId() == null))
                .orElseThrow(() -> new ResourceNotFoundException(
                        "No employee is registered for this account. Ask your administrator"));
        employee.setKeycloakUserId(userId);
        return employee;
    }

    public Employee requireOfMyCity(Long id) {
        currentUser.requireRole(Role.ADMIN);
        Employee employee = employees.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Employee not found with id: " + id));
        currentUser.requireAdminOf(employee.getCityId());
        return employee;
    }

    /** The signed-in employee, only if this is their own id. */
    public Employee requireSelf(Long id) {
        Employee me = requireMe();
        if (!me.getId().equals(id)) {
            throw new ForbiddenException("Access denied: this is another employee");
        }
        return me;
    }

    public Employee requireVisible(Long id) {
        return currentUser.requireRole(Role.ADMIN, Role.EMPLOYEE).isAdmin() ? requireOfMyCity(id) : requireSelf(id);
    }
}
