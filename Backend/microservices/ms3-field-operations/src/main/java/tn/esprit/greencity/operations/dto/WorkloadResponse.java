package tn.esprit.greencity.operations.dto;

/** Unfinished tasks of an employee, and how many of them are due within two days or late. */
public record WorkloadResponse(Long employeeId, int activeTasks, int dueSoon) {
}
