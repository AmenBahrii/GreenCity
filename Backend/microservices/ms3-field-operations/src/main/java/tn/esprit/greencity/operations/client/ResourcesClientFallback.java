package tn.esprit.greencity.operations.client;

import org.springframework.cloud.openfeign.FallbackFactory;
import org.springframework.stereotype.Component;

/** Reports MS4 as unavailable; AssignmentService then keeps the task in PENDING_RESOURCES. */
@Component
public class ResourcesClientFallback implements FallbackFactory<ResourcesClient> {

    private final RemoteErrors remoteErrors;

    public ResourcesClientFallback(RemoteErrors remoteErrors) {
        this.remoteErrors = remoteErrors;
    }

    @Override
    public ResourcesClient create(Throwable cause) {
        return reservation -> {
            throw remoteErrors.translate(cause, "Municipal resources (MS4) is not answering");
        };
    }
}
