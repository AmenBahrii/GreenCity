package tn.esprit.greencity.operations.client;

import feign.RequestInterceptor;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;

/** Calls to other services carry the user's own token, so their role and city are checked there too. */
@Configuration
public class TokenRelay {

    @Bean
    RequestInterceptor relayUserToken() {
        return request -> {
            if (SecurityContextHolder.getContext().getAuthentication() instanceof JwtAuthenticationToken token) {
                request.header("Authorization", "Bearer " + token.getToken().getTokenValue());
            }
        };
    }
}
