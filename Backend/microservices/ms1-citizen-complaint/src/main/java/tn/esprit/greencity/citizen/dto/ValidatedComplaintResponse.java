package tn.esprit.greencity.citizen.dto;

import com.fasterxml.jackson.annotation.JsonUnwrapped;

/** The validated complaint, plus the recommendation, or recommendationFallback = true when MS5 gave none. */
public record ValidatedComplaintResponse(
        @JsonUnwrapped ComplaintDetailResponse complaint,
        RecommendationResponse recommendation,
        boolean recommendationFallback) {
}
