package tn.esprit.greencity.citizen.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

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
import org.springframework.test.web.servlet.MvcResult;
import tn.esprit.greencity.citizen.dto.AttachmentRequest;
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
import tn.esprit.greencity.citizen.security.CurrentUser;

@SpringBootTest(properties = "eureka.client.enabled=false")
@AutoConfigureMockMvc
@ActiveProfiles("test")
class AttachmentControllerTest {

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

    private Complaint complaintA;
    private Complaint complaintB;

    @BeforeEach
    void setUp() {
        attachmentRepository.deleteAll();
        historyRepository.deleteAll();
        complaintRepository.deleteAll();
        citizenProfileRepository.deleteAll();
        cityRepository.deleteAll();

        City tunis = cityRepository.save(new City("Tunis", "Tunis", "Addr 1", "1000", true));
        complaintA = saveComplaint("citizen-a", tunis, "Dump A");
        complaintB = saveComplaint("citizen-b", tunis, "Dump B");
    }

    private Complaint saveComplaint(String owner, City city, String title) {
        LocalDateTime now = LocalDateTime.now();
        Complaint complaint = new Complaint();
        complaint.setCitizenKeycloakId(owner);
        complaint.setCity(city);
        complaint.setCategory(ProblemCategory.ILLEGAL_DUMPING);
        complaint.setTitle(title);
        complaint.setDescription("Description for " + title);
        complaint.setLatitude(36.8);
        complaint.setLongitude(10.18);
        complaint.setPriority(Priority.MEDIUM);
        complaint.setStatus(ComplaintStatus.SUBMITTED);
        complaint.setCreatedAt(now);
        complaint.addStatusHistory(null, ComplaintStatus.SUBMITTED, owner, "Complaint submitted", now);
        return complaintRepository.save(complaint);
    }

    private Long addAttachmentFor(String owner, Long complaintId, AttachmentRequest request) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/v1/complaints/{id}/attachments", complaintId)
                        .header(CurrentUser.HEADER_USER_ID, owner)
                        .header(CurrentUser.HEADER_USER_ROLE, "CITIZEN")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andReturn();
        return objectMapper.readTree(result.getResponse().getContentAsString()).get("id").asLong();
    }

    @Test
    void missingHeadersReturn401() throws Exception {
        mockMvc.perform(get("/api/v1/complaints/{id}/attachments", complaintA.getId()))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(post("/api/v1/complaints/{id}/attachments", complaintA.getId())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(
                                new AttachmentRequest("https://cdn.example.com/a.jpg", "image/jpeg"))))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void ownerCanAddListAndSeeAttachmentsAndHistoryInComplaintDetails() throws Exception {
        AttachmentRequest photo = new AttachmentRequest("https://cdn.example.com/photos/dump.jpg", "image/jpeg");
        AttachmentRequest png = new AttachmentRequest("http://localhost:9000/bucket/img.png", "image/png");
        AttachmentRequest pdf = new AttachmentRequest("https://cdn.example.com/report.pdf", "application/pdf");

        mockMvc.perform(post("/api/v1/complaints/{id}/attachments", complaintA.getId())
                        .header(CurrentUser.HEADER_USER_ID, "citizen-a")
                        .header(CurrentUser.HEADER_USER_ROLE, "CITIZEN")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(photo)))
                .andExpect(status().isCreated())
                .andExpect(header().exists("Location"))
                .andExpect(jsonPath("$.id").isNumber())
                .andExpect(jsonPath("$.complaintId").value(complaintA.getId()))
                .andExpect(jsonPath("$.fileUrl").value("https://cdn.example.com/photos/dump.jpg"))
                .andExpect(jsonPath("$.fileType").value("image/jpeg"))
                .andExpect(jsonPath("$.uploadedAt").exists());

        addAttachmentFor("citizen-a", complaintA.getId(), png);
        addAttachmentFor("citizen-a", complaintA.getId(), pdf);

        // Owner sees all 3 attachments
        mockMvc.perform(get("/api/v1/complaints/{id}/attachments", complaintA.getId())
                        .header(CurrentUser.HEADER_USER_ID, "citizen-a")
                        .header(CurrentUser.HEADER_USER_ROLE, "CITIZEN"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(3)));

        // Admin also sees all 3 attachments
        mockMvc.perform(get("/api/v1/complaints/{id}/attachments", complaintA.getId())
                        .header(CurrentUser.HEADER_USER_ID, "admin-1")
                        .header(CurrentUser.HEADER_USER_ROLE, "ADMIN"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(3)));

        // GET /complaints/{id} includes both attachments and history
        mockMvc.perform(get("/api/v1/complaints/{id}", complaintA.getId())
                        .header(CurrentUser.HEADER_USER_ID, "citizen-a")
                        .header(CurrentUser.HEADER_USER_ROLE, "CITIZEN"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.attachments", hasSize(3)))
                .andExpect(jsonPath("$.history", hasSize(1)))
                .andExpect(jsonPath("$.history[0].newStatus").value("SUBMITTED"));
    }

    @Test
    void validatesFileUrlAndFileType() throws Exception {
        String tooLongUrl = "https://cdn.example.com/" + "a".repeat(500) + ".jpg";

        for (AttachmentRequest invalid : new AttachmentRequest[] {
                new AttachmentRequest("ftp://cdn.example.com/a.jpg", "image/jpeg"),
                new AttachmentRequest("javascript:alert(1)", "image/jpeg"),
                new AttachmentRequest("https://", "image/jpeg"),
                new AttachmentRequest(tooLongUrl, "image/jpeg"),
                new AttachmentRequest("https://cdn.example.com/a.gif", "image/gif"),
                new AttachmentRequest("https://cdn.example.com/a.txt", "text/plain"),
                new AttachmentRequest("", "")
        }) {
            mockMvc.perform(post("/api/v1/complaints/{id}/attachments", complaintA.getId())
                            .header(CurrentUser.HEADER_USER_ID, "citizen-a")
                            .header(CurrentUser.HEADER_USER_ROLE, "CITIZEN")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(invalid)))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.status").value(400));
        }
    }

    @Test
    void enforcesOwnershipRules() throws Exception {
        Long attId = addAttachmentFor("citizen-a", complaintA.getId(),
                new AttachmentRequest("https://cdn.example.com/a.jpg", "image/jpeg"));

        // Other citizen cannot list, add, or delete
        mockMvc.perform(get("/api/v1/complaints/{id}/attachments", complaintA.getId())
                        .header(CurrentUser.HEADER_USER_ID, "citizen-b")
                        .header(CurrentUser.HEADER_USER_ROLE, "CITIZEN"))
                .andExpect(status().isForbidden());

        mockMvc.perform(post("/api/v1/complaints/{id}/attachments", complaintA.getId())
                        .header(CurrentUser.HEADER_USER_ID, "citizen-b")
                        .header(CurrentUser.HEADER_USER_ROLE, "CITIZEN")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(
                                new AttachmentRequest("https://cdn.example.com/b.jpg", "image/jpeg"))))
                .andExpect(status().isForbidden());

        mockMvc.perform(delete("/api/v1/complaints/{id}/attachments/{attId}", complaintA.getId(), attId)
                        .header(CurrentUser.HEADER_USER_ID, "citizen-b")
                        .header(CurrentUser.HEADER_USER_ROLE, "CITIZEN"))
                .andExpect(status().isForbidden());

        // Admin cannot add or delete (owner only)
        mockMvc.perform(post("/api/v1/complaints/{id}/attachments", complaintA.getId())
                        .header(CurrentUser.HEADER_USER_ID, "admin-1")
                        .header(CurrentUser.HEADER_USER_ROLE, "ADMIN")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(
                                new AttachmentRequest("https://cdn.example.com/c.jpg", "image/jpeg"))))
                .andExpect(status().isForbidden());

        mockMvc.perform(delete("/api/v1/complaints/{id}/attachments/{attId}", complaintA.getId(), attId)
                        .header(CurrentUser.HEADER_USER_ID, "admin-1")
                        .header(CurrentUser.HEADER_USER_ROLE, "ADMIN"))
                .andExpect(status().isForbidden());
    }

    @Test
    void rejectsChangesWhenComplaintNotSubmittedAndAllowsDeleteWhileSubmitted() throws Exception {
        Long attId = addAttachmentFor("citizen-a", complaintA.getId(),
                new AttachmentRequest("https://cdn.example.com/a.jpg", "image/jpeg"));

        complaintA.setStatus(ComplaintStatus.VALIDATED);
        complaintRepository.save(complaintA);

        mockMvc.perform(post("/api/v1/complaints/{id}/attachments", complaintA.getId())
                        .header(CurrentUser.HEADER_USER_ID, "citizen-a")
                        .header(CurrentUser.HEADER_USER_ROLE, "CITIZEN")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(
                                new AttachmentRequest("https://cdn.example.com/b.jpg", "image/jpeg"))))
                .andExpect(status().isConflict());

        mockMvc.perform(delete("/api/v1/complaints/{id}/attachments/{attId}", complaintA.getId(), attId)
                        .header(CurrentUser.HEADER_USER_ID, "citizen-a")
                        .header(CurrentUser.HEADER_USER_ROLE, "CITIZEN"))
                .andExpect(status().isConflict());

        // Restore SUBMITTED -> delete succeeds
        complaintA.setStatus(ComplaintStatus.SUBMITTED);
        complaintRepository.save(complaintA);

        mockMvc.perform(delete("/api/v1/complaints/{id}/attachments/{attId}", complaintA.getId(), attId)
                        .header(CurrentUser.HEADER_USER_ID, "citizen-a")
                        .header(CurrentUser.HEADER_USER_ROLE, "CITIZEN"))
                .andExpect(status().isNoContent());

        assertThat(attachmentRepository.findById(attId)).isEmpty();
    }

    @Test
    void deleteRejectsAttachmentFromDifferentComplaintAndComplaintDeleteCascadesAttachments() throws Exception {
        Long attOnB = addAttachmentFor("citizen-b", complaintB.getId(),
                new AttachmentRequest("https://cdn.example.com/b.jpg", "image/jpeg"));

        // citizen-a owns complaintA, cannot delete complaintB's attachment via complaintA URL
        mockMvc.perform(delete("/api/v1/complaints/{id}/attachments/{attId}", complaintA.getId(), attOnB)
                        .header(CurrentUser.HEADER_USER_ID, "citizen-a")
                        .header(CurrentUser.HEADER_USER_ROLE, "CITIZEN"))
                .andExpect(status().isNotFound());

        // Hard deleting complaintB cascades and removes its attachment
        mockMvc.perform(delete("/api/v1/complaints/{id}", complaintB.getId())
                        .header(CurrentUser.HEADER_USER_ID, "citizen-b")
                        .header(CurrentUser.HEADER_USER_ROLE, "CITIZEN"))
                .andExpect(status().isNoContent());

        assertThat(attachmentRepository.findByComplaintIdOrderByUploadedAtAscIdAsc(complaintB.getId())).isEmpty();
    }
}
