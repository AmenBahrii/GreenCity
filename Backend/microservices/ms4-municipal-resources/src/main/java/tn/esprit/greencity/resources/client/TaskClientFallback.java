package tn.esprit.greencity.resources.client;

import org.springframework.cloud.openfeign.FallbackFactory;
import org.springframework.stereotype.Component;

/** Without MS3 nobody can confirm whose task it is, so the request is refused rather than guessed. */
@Component
public class TaskClientFallback implements FallbackFactory<TaskClient> {

    private final RemoteErrors remoteErrors;

    public TaskClientFallback(RemoteErrors remoteErrors) {
        this.remoteErrors = remoteErrors;
    }

    @Override
    public TaskClient create(Throwable cause) {
        return id -> {
            throw remoteErrors.translate(cause,
                    "Field operations (MS3) is not answering, so the task cannot be checked. Try again in a moment");
        };
    }
}
