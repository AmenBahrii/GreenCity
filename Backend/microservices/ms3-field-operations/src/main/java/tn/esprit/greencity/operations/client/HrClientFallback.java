package tn.esprit.greencity.operations.client;

import org.springframework.cloud.openfeign.FallbackFactory;
import org.springframework.stereotype.Component;

/** Without MS2 nobody can confirm the employee, so the request is refused rather than guessed. */
@Component
public class HrClientFallback implements FallbackFactory<HrClient> {

    private static final String UNAVAILABLE = "Human resources (MS2) is not answering, so the employee cannot be checked. Try again in a moment";

    private final RemoteErrors remoteErrors;

    public HrClientFallback(RemoteErrors remoteErrors) {
        this.remoteErrors = remoteErrors;
    }

    @Override
    public HrClient create(Throwable cause) {
        return new HrClient() {
            @Override
            public EmployeeDto getEmployee(Long id) {
                throw remoteErrors.translate(cause, UNAVAILABLE);
            }

            @Override
            public EmployeeDto getMe() {
                throw remoteErrors.translate(cause, UNAVAILABLE);
            }
        };
    }
}
