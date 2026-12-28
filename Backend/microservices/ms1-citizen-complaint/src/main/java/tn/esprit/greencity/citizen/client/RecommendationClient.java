package tn.esprit.greencity.citizen.client;

import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import tn.esprit.greencity.citizen.dto.RecommendationResponse;
import tn.esprit.greencity.citizen.entity.Priority;
import tn.esprit.greencity.citizen.entity.ProblemCategory;

/** MS5. */
@FeignClient(name = "ms5-ai-recommendation", fallbackFactory = RecommendationClientFallback.class)
public interface RecommendationClient {

    record RecommendationRequest(Long complaintId, ProblemCategory problemCategory, Priority priority, Long cityId) {
    }

    /** Null when no recommendation can be made at the moment. */
    @PostMapping("/api/v1/recommendations/employees")
    RecommendationResponse recommend(@RequestBody RecommendationRequest request);
}
