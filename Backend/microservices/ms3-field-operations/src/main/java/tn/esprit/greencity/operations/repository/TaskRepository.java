package tn.esprit.greencity.operations.repository;

import java.util.Collection;
import java.util.List;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import tn.esprit.greencity.operations.entity.Task;
import tn.esprit.greencity.operations.entity.TaskAssignment;
import tn.esprit.greencity.operations.entity.TaskStatus;

public interface TaskRepository extends JpaRepository<Task, Long> {

    boolean existsByComplaintId(Long complaintId);

    @Query("""
            select t from Task t
            where t.cityId = :cityId
              and (:complaintId is null or t.complaintId = :complaintId)
              and (:status is null or t.status = :status)""")
    Page<Task> findInCity(Long cityId, Long complaintId, TaskStatus status, Pageable pageable);

    @Query("""
            select t from Task t
            where (:status is null or t.status = :status)
              and exists (select a from TaskAssignment a where a.task = t and a.employeeId = :employeeId
                and a.assignmentStatus <> tn.esprit.greencity.operations.entity.AssignmentStatus.REASSIGNED)""")
    Page<Task> findOfEmployee(Long employeeId, TaskStatus status, Pageable pageable);

    @Query("""
            select a from TaskAssignment a join fetch a.task t
            where t.cityId = :cityId and t.status in :statuses
              and a.assignmentStatus <> tn.esprit.greencity.operations.entity.AssignmentStatus.REASSIGNED""")
    List<TaskAssignment> findAssignmentsInCity(Long cityId, Collection<TaskStatus> statuses);
}
