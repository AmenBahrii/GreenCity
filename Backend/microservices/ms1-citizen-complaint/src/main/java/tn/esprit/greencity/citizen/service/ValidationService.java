package tn.esprit.greencity.citizen.service;

import org.springframework.stereotype.Service;
import tn.esprit.greencity.citizen.client.RecommendationClient;
import tn.esprit.greencity.citizen.client.RecommendationClient.RecommendationRequest;
import tn.esprit.greencity.citizen.dto.ComplaintDetailResponse;
import tn.esprit.greencity.citizen.dto.RecommendationResponse;
import tn.esprit.greencity.citizen.dto.ValidateComplaintRequest;
import tn.esprit.greencity.citizen.dto.ValidatedComplaintResponse;

/** Saves the validation first, then asks MS5, so a slow or stopped MS5 never blocks or undoes it. */
@Service
public class ValidationService {

    private final ComplaintService complaintService;
    private final RecommendationClient recommendationClient;

    public ValidationService(ComplaintService complaintService, RecommendationClient recommendationClient) {
        this.complaintService = complaintService;
        this.recommendationClient = recommendationClient;
    }

    public ValidatedComplaintResponse validate(Long id, ValidateComplaintRequest request) {
        ComplaintDetailResponse complaint = complaintService.validate(id, request);
        RecommendationResponse recommendation = recommendationClient.recommend(new RecommendationRequest(
                complaint.id(), complaint.category(), complaint.priority(), complaint.city().id()));
        return new ValidatedComplaintResponse(complaint, recommendation, recommendation == null);
    }
}
