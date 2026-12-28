package tn.esprit.greencity.citizen.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.startsWith;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static tn.esprit.greencity.citizen.security.TestTokens.admin;
import static tn.esprit.greencity.citizen.security.TestTokens.citizen;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.LocalDateTime;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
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
class AttachmentControllerTest {

    private static final byte[] JPEG = {(byte) 0xFF, (byte) 0xD8, (byte) 0xFF, 1};
    private static final byte[] PNG = {(byte) 0x89, 'P', 'N', 'G', 1};
    private static final byte[] PDF = {'%', 'P', 'D', 'F', 1};

    private static MockMultipartFile file(byte[] content) {
        return new MockMultipartFile("file", "photo.jpg", "image/jpeg", content);
    }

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

    private Long addAttachmentFor(String owner, Long complaintId, byte[] content) throws Exception {
        MvcResult result = mockMvc.perform(multipart("/api/v1/complaints/{id}/attachments", complaintId)
                        .file(file(content))
                        .with(citizen(owner)))
                .andExpect(status().isCreated())
                .andReturn();
        return objectMapper.readTree(result.getResponse().getContentAsString()).get("id").asLong();
    }

    @Test
    void missingTokenReturns401() throws Exception {
        mockMvc.perform(get("/api/v1/complaints/{id}/attachments", complaintA.getId()))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(multipart("/api/v1/complaints/{id}/attachments", complaintA.getId())
                        .file(file(JPEG)))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void ownerCanAddListAndSeeAttachmentsAndHistoryInComplaintDetails() throws Exception {
        mockMvc.perform(multipart("/api/v1/complaints/{id}/attachments", complaintA.getId())
                        .file(file(JPEG))
                        .with(citizen("citizen-a")))
                .andExpect(status().isCreated())
                .andExpect(header().exists("Location"))
                .andExpect(jsonPath("$.id").isNumber())
                .andExpect(jsonPath("$.complaintId").value(complaintA.getId()))
                .andExpect(jsonPath("$.fileUrl").value(startsWith("/api/v1/complaints/" + complaintA.getId() + "/attachments/files/")))
                .andExpect(jsonPath("$.fileType").value("image/jpeg"))
                .andExpect(jsonPath("$.uploadedAt").exists());

        addAttachmentFor("citizen-a", complaintA.getId(), PNG);
        addAttachmentFor("citizen-a", complaintA.getId(), PDF);

        // Owner sees all 3 attachments
        mockMvc.perform(get("/api/v1/complaints/{id}/attachments", complaintA.getId())
                        .with(citizen("citizen-a")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(3)));

        // Admin also sees all 3 attachments
        mockMvc.perform(get("/api/v1/complaints/{id}/attachments", complaintA.getId())
                        .with(admin("admin-1", complaintA.getCity().getId())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(3)));

        // GET /complaints/{id} includes both attachments and history
        mockMvc.perform(get("/api/v1/complaints/{id}", complaintA.getId())
                        .with(citizen("citizen-a")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.attachments", hasSize(3)))
                .andExpect(jsonPath("$.history", hasSize(1)))
                .andExpect(jsonPath("$.history[0].newStatus").value("SUBMITTED"));
    }

    @Test
    void acceptsOnlyImagesAndPdfWhateverTheFileClaimsToBe() throws Exception {
        for (byte[] content : new byte[][] {"<script>alert(1)</script>".getBytes(), "GIF89a".getBytes(), {}}) {
            mockMvc.perform(multipart("/api/v1/complaints/{id}/attachments", complaintA.getId())
                            .file(file(content))
                            .with(citizen("citizen-a")))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.status").value(400));
        }
        assertThat(attachmentRepository.count()).isZero();
    }

    @Test
    void fileIsServedToTheOwnerAndTheCityAdminUntilItIsDeleted() throws Exception {
        Long id = addAttachmentFor("citizen-a", complaintA.getId(), PNG);
        String url = attachmentRepository.findById(id).orElseThrow().getFileUrl();
        Long cityId = complaintA.getCity().getId();

        for (var allowed : List.of(citizen("citizen-a"), admin("admin-1", cityId))) {
            mockMvc.perform(get(url).with(allowed))
                    .andExpect(status().isOk())
                    .andExpect(content().contentType(MediaType.IMAGE_PNG))
                    .andExpect(content().bytes(PNG));
        }
        for (var refused : List.of(citizen("citizen-b"), admin("admin-2", cityId + 1))) {
            mockMvc.perform(get(url).with(refused)).andExpect(status().isForbidden());
        }

        mockMvc.perform(delete("/api/v1/complaints/{id}/attachments/{attId}", complaintA.getId(), id)
                        .with(citizen("citizen-a")))
                .andExpect(status().isNoContent());
        mockMvc.perform(get(url).with(citizen("citizen-a"))).andExpect(status().isNotFound());
    }

    @Test
    void enforcesOwnershipRules() throws Exception {
        Long attId = addAttachmentFor("citizen-a", complaintA.getId(), JPEG);

        // Other citizen cannot list, add, or delete
        mockMvc.perform(get("/api/v1/complaints/{id}/attachments", complaintA.getId())
                        .with(citizen("citizen-b")))
                .andExpect(status().isForbidden());

        mockMvc.perform(multipart("/api/v1/complaints/{id}/attachments", complaintA.getId())
                        .file(file(JPEG))
                        .with(citizen("citizen-b")))
                .andExpect(status().isForbidden());

        mockMvc.perform(delete("/api/v1/complaints/{id}/attachments/{attId}", complaintA.getId(), attId)
                        .with(citizen("citizen-b")))
                .andExpect(status().isForbidden());

        // Admin cannot add or delete (owner only)
        mockMvc.perform(multipart("/api/v1/complaints/{id}/attachments", complaintA.getId())
                        .file(file(JPEG))
                        .with(admin("admin-1", complaintA.getCity().getId())))
                .andExpect(status().isForbidden());

        mockMvc.perform(delete("/api/v1/complaints/{id}/attachments/{attId}", complaintA.getId(), attId)
                        .with(admin("admin-1", complaintA.getCity().getId())))
                .andExpect(status().isForbidden());
    }

    @Test
    void rejectsChangesWhenComplaintNotSubmittedAndAllowsDeleteWhileSubmitted() throws Exception {
        Long attId = addAttachmentFor("citizen-a", complaintA.getId(), JPEG);

        complaintA.setStatus(ComplaintStatus.VALIDATED);
        complaintRepository.save(complaintA);

        mockMvc.perform(multipart("/api/v1/complaints/{id}/attachments", complaintA.getId())
                        .file(file(JPEG))
                        .with(citizen("citizen-a")))
                .andExpect(status().isConflict());

        mockMvc.perform(delete("/api/v1/complaints/{id}/attachments/{attId}", complaintA.getId(), attId)
                        .with(citizen("citizen-a")))
                .andExpect(status().isConflict());

        // Restore SUBMITTED -> delete succeeds
        complaintA.setStatus(ComplaintStatus.SUBMITTED);
        complaintRepository.save(complaintA);

        mockMvc.perform(delete("/api/v1/complaints/{id}/attachments/{attId}", complaintA.getId(), attId)
                        .with(citizen("citizen-a")))
                .andExpect(status().isNoContent());

        assertThat(attachmentRepository.findById(attId)).isEmpty();
    }

    @Test
    void deleteRejectsAttachmentFromDifferentComplaintAndComplaintDeleteCascadesAttachments() throws Exception {
        Long attOnB = addAttachmentFor("citizen-b", complaintB.getId(), JPEG);

        // citizen-a owns complaintA, cannot delete complaintB's attachment via complaintA URL
        mockMvc.perform(delete("/api/v1/complaints/{id}/attachments/{attId}", complaintA.getId(), attOnB)
                        .with(citizen("citizen-a")))
                .andExpect(status().isNotFound());

        // Hard deleting complaintB cascades and removes its attachment
        mockMvc.perform(delete("/api/v1/complaints/{id}", complaintB.getId())
                        .with(citizen("citizen-b")))
                .andExpect(status().isNoContent());

        assertThat(attachmentRepository.findByComplaintIdOrderByUploadedAtAscIdAsc(complaintB.getId())).isEmpty();
    }
}
