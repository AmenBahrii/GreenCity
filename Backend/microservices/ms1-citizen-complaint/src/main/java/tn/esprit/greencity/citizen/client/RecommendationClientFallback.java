package tn.esprit.greencity.citizen.client;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.cloud.openfeign.FallbackFactory;
import org.springframework.stereotype.Component;

/** A complaint can be validated without MS5: the administrator then chooses the employee alone. */
@Component
public class RecommendationClientFallback implements FallbackFactory<RecommendationClient> {

    private static final Logger log = LoggerFactory.getLogger(RecommendationClientFallback.class);

    @Override
    public RecommendationClient create(Throwable cause) {
        return request -> {
            log.warn("No recommendation for complaint {}: {}", request.complaintId(), cause.toString());
            return null;
        };
    }
}
