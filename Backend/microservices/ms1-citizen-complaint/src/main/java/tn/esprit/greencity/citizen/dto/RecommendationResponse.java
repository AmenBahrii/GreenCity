package tn.esprit.greencity.citizen.dto;

import java.util.List;

/** The employees MS5 suggests, best first. */
public record RecommendationResponse(
        String recommendationId,
        Long complaintId,
        String algorithmVersion,
        List<Candidate> candidates,
        boolean workloadUnavailable,
        String warning) {

    public record Candidate(
            Long employeeId,
            String employeeName,
            int rank,
            double totalScore,
            double specialtyScore,
            double availabilityScore,
            double workloadScore,
            double overtimeScore,
            double deadlineScore,
            String explanation) {
    }
}
