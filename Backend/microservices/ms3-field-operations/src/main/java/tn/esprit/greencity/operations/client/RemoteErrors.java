package tn.esprit.greencity.operations.client;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import feign.FeignException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import tn.esprit.greencity.operations.exception.BadRequestException;
import tn.esprit.greencity.operations.exception.ConflictException;
import tn.esprit.greencity.operations.exception.ForbiddenException;
import tn.esprit.greencity.operations.exception.ResourceNotFoundException;
import tn.esprit.greencity.operations.exception.ServiceUnavailableException;

/** Tells a refusal by the other service (passed on as it is) from a service that does not answer. */
@Component
public class RemoteErrors {

    private static final Logger log = LoggerFactory.getLogger(RemoteErrors.class);

    private final ObjectMapper objectMapper;

    public RemoteErrors(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
    }

    public RuntimeException translate(Throwable cause, String unavailableMessage) {
        if (cause instanceof FeignException.FeignClientException refusal) {
            switch (refusal.status()) {
                case 400:
                    return new BadRequestException(messageOf(refusal));
                case 403:
                    return new ForbiddenException(messageOf(refusal));
                case 404:
                    return new ResourceNotFoundException(messageOf(refusal));
                case 409:
                    return new ConflictException(messageOf(refusal));
                default:
                    break;
            }
        }
        log.warn("{}: {}", unavailableMessage, cause.toString());
        return new ServiceUnavailableException(unavailableMessage);
    }

    private String messageOf(FeignException refusal) {
        try {
            return objectMapper.readTree(refusal.contentUTF8()).path("message").asText("Refused by another service");
        } catch (JsonProcessingException ex) {
            return "Refused by another service";
        }
    }
}
