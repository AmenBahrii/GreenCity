package tn.esprit.greencity.citizen.controller;

import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static tn.esprit.greencity.citizen.security.TestTokens.admin;
import static tn.esprit.greencity.citizen.security.TestTokens.citizen;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.LocalDateTime;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import tn.esprit.greencity.citizen.dto.RejectComplaintRequest;
import tn.esprit.greencity.citizen.dto.ValidateComplaintRequest;
import tn.esprit.greencity.citizen.entity.City;
import tn.esprit.greencity.citizen.entity.Complaint;
import tn.esprit.greencity.citizen.entity.ComplaintStatus;
import tn.esprit.greencity.citizen.entity.Priority;
import tn.esprit.greencity.citizen.entity.ProblemCategory;
import tn.esprit.greencity.citizen.repository.CitizenProfileRepository;
import tn.esprit.greencity.citizen.repository.CityRepository;
import tn.esprit.greencity.citizen.repository.ComplaintRepository;
import tn.esprit.greencity.citizen.repository.ComplaintStatusHistoryRepository;
import tn.esprit.greencity.citizen.repository.ReportAttachmentRepository;

@SpringBootTest(properties = "eureka.client.enabled=false")
@AutoConfigureMockMvc
@ActiveProfiles("test")
class ComplaintValidationControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private ReportAttachmentRepository attachmentRepository;

    @Autowired
    private ComplaintStatusHistoryRepository historyRepository;

    @Autowired
    private ComplaintRepository complaintRepository;

    @Autowired
    private CitizenProfileRepository citizenProfileRepository;

    @Autowired
    private CityRepository cityRepository;

    private City tunis;

    @BeforeEach
    void setUp() {
        attachmentRepository.deleteAll();
        historyRepository.deleteAll();
        complaintRepository.deleteAll();
        citizenProfileRepository.deleteAll();
        cityRepository.deleteAll();

        tunis = cityRepository.save(new City("Tunis", "Tunis", "Addr 1", "1000", true));
    }

    private Complaint saveComplaint(ComplaintStatus status, Priority priority) {
        LocalDateTime now = LocalDateTime.now();
        Complaint complaint = new Complaint();
        complaint.setCitizenKeycloakId("citizen-a");
        complaint.setCity(tunis);
        complaint.setCategory(ProblemCategory.DAMAGED_TREE);
        complaint.setTitle("Fallen branch");
        complaint.setDescription("Blocking the sidewalk");
        complaint.setLatitude(36.8);
        complaint.setLongitude(10.18);
        complaint.setPriority(priority);
        complaint.setStatus(status);
        complaint.setCreatedAt(now);
        complaint.addStatusHistory(null, ComplaintStatus.SUBMITTED, "citizen-a", "Complaint submitted", now);
        return complaintRepository.save(complaint);
    }

    @Test
    void missingTokenReturns401() throws Exception {
        Complaint complaint = saveComplaint(ComplaintStatus.SUBMITTED, Priority.MEDIUM);

        mockMvc.perform(put("/api/v1/complaints/{id}/validate", complaint.getId()))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(put("/api/v1/complaints/{id}/reject", complaint.getId())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new RejectComplaintRequest("Duplicate"))))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void citizenGets403OnValidateAndReject() throws Exception {
        Complaint complaint = saveComplaint(ComplaintStatus.SUBMITTED, Priority.MEDIUM);

        mockMvc.perform(put("/api/v1/complaints/{id}/validate", complaint.getId())
                        .with(citizen("citizen-a")))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status").value(403));

        mockMvc.perform(put("/api/v1/complaints/{id}/reject", complaint.getId())
                        .with(citizen("citizen-a"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new RejectComplaintRequest("Duplicate"))))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status").value(403));
    }

    @Test
    void adminCanValidateFromSubmittedWithoutBodyKeepingExistingPriority() throws Exception {
        Complaint complaint = saveComplaint(ComplaintStatus.SUBMITTED, Priority.MEDIUM);

        mockMvc.perform(put("/api/v1/complaints/{id}/validate", complaint.getId())
                        .with(admin("admin-1", tunis.getId())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("VALIDATED"))
                .andExpect(jsonPath("$.priority").value("MEDIUM"))
                .andExpect(jsonPath("$.validatedBy").value("admin-1"))
                .andExpect(jsonPath("$.validatedAt").exists())
                .andExpect(jsonPath("$.history", hasSize(2)))
                .andExpect(jsonPath("$.history[1].oldStatus").value("SUBMITTED"))
                .andExpect(jsonPath("$.history[1].newStatus").value("VALIDATED"))
                .andExpect(jsonPath("$.history[1].changedBy").value("admin-1"));
    }

    @Test
    void adminCanValidateFromUnderReviewAndOverridePriority() throws Exception {
        Complaint complaint = saveComplaint(ComplaintStatus.UNDER_REVIEW, Priority.LOW);

        mockMvc.perform(put("/api/v1/complaints/{id}/validate", complaint.getId())
                        .with(admin("admin-2", tunis.getId()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new ValidateComplaintRequest(Priority.CRITICAL))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("VALIDATED"))
                .andExpect(jsonPath("$.priority").value("CRITICAL"))
                .andExpect(jsonPath("$.validatedBy").value("admin-2"))
                .andExpect(jsonPath("$.validatedAt").exists())
                .andExpect(jsonPath("$.history", hasSize(2)))
                .andExpect(jsonPath("$.history[1].oldStatus").value("UNDER_REVIEW"))
                .andExpect(jsonPath("$.history[1].newStatus").value("VALIDATED"))
                .andExpect(jsonPath("$.history[1].changedBy").value("admin-2"));
    }

    @Test
    void adminCanRejectFromSubmittedOrUnderReviewAndReasonIsStoredInHistory() throws Exception {
        Complaint submitted = saveComplaint(ComplaintStatus.SUBMITTED, Priority.MEDIUM);
        Complaint underReview = saveComplaint(ComplaintStatus.UNDER_REVIEW, Priority.HIGH);

        mockMvc.perform(put("/api/v1/complaints/{id}/reject", submitted.getId())
                        .with(admin("admin-1", tunis.getId()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new RejectComplaintRequest("  Duplicate report  "))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("REJECTED"))
                .andExpect(jsonPath("$.history", hasSize(2)))
                .andExpect(jsonPath("$.history[1].oldStatus").value("SUBMITTED"))
                .andExpect(jsonPath("$.history[1].newStatus").value("REJECTED"))
                .andExpect(jsonPath("$.history[1].changedBy").value("admin-1"))
                .andExpect(jsonPath("$.history[1].comment").value("Duplicate report"));

        mockMvc.perform(put("/api/v1/complaints/{id}/reject", underReview.getId())
                        .with(admin("admin-1", tunis.getId()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new RejectComplaintRequest("Outside municipality"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("REJECTED"))
                .andExpect(jsonPath("$.history[1].oldStatus").value("UNDER_REVIEW"))
                .andExpect(jsonPath("$.history[1].comment").value("Outside municipality"));
    }

    @Test
    void rejectRequiresNonBlankReason() throws Exception {
        Complaint complaint = saveComplaint(ComplaintStatus.SUBMITTED, Priority.MEDIUM);

        mockMvc.perform(put("/api/v1/complaints/{id}/reject", complaint.getId())
                        .with(admin("admin-1", tunis.getId()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new RejectComplaintRequest("   "))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors.reason").exists());

        mockMvc.perform(put("/api/v1/complaints/{id}/reject", complaint.getId())
                        .with(admin("admin-1", tunis.getId()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors.reason").exists());
    }

    @Test
    void validateAndRejectReturn409ForInvalidStatuses() throws Exception {
        for (ComplaintStatus invalidStatus : new ComplaintStatus[] {
                ComplaintStatus.VALIDATED,
                ComplaintStatus.REJECTED,
                ComplaintStatus.ASSIGNED,
                ComplaintStatus.IN_PROGRESS,
                ComplaintStatus.RESOLVED
        }) {
            Complaint complaint = saveComplaint(invalidStatus, Priority.MEDIUM);

            mockMvc.perform(put("/api/v1/complaints/{id}/validate", complaint.getId())
                            .with(admin("admin-1", tunis.getId())))
                    .andExpect(status().isConflict())
                    .andExpect(jsonPath("$.status").value(409));

            mockMvc.perform(put("/api/v1/complaints/{id}/reject", complaint.getId())
                            .with(admin("admin-1", tunis.getId()))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(new RejectComplaintRequest("Too late"))))
                    .andExpect(status().isConflict())
                    .andExpect(jsonPath("$.status").value(409));
        }
    }

    @Test
    void validateAndRejectReturn404WhenComplaintMissing() throws Exception {
        mockMvc.perform(put("/api/v1/complaints/{id}/validate", 99999L)
                        .with(admin("admin-1", tunis.getId())))
                .andExpect(status().isNotFound());

        mockMvc.perform(put("/api/v1/complaints/{id}/reject", 99999L)
                        .with(admin("admin-1", tunis.getId()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new RejectComplaintRequest("Missing"))))
                .andExpect(status().isNotFound());
    }

    @Test
    void adminOfAnotherCityCannotValidateOrReject() throws Exception {
        Complaint complaint = saveComplaint(ComplaintStatus.SUBMITTED, Priority.MEDIUM);
        Long otherCity = tunis.getId() + 1;

        mockMvc.perform(put("/api/v1/complaints/{id}/validate", complaint.getId())
                        .with(admin("admin-2", otherCity)))
                .andExpect(status().isForbidden());
        mockMvc.perform(put("/api/v1/complaints/{id}/reject", complaint.getId())
                        .with(admin("admin-2", otherCity))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new RejectComplaintRequest("Not mine"))))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/api/v1/complaints/{id}", complaint.getId())
                        .with(admin("admin-1", tunis.getId())))
                .andExpect(jsonPath("$.status").value("SUBMITTED"));
    }
}
