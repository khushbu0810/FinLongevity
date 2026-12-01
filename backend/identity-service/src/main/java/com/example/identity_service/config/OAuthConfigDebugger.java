
package com.example.identity_service.config;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

@Component
public class OAuthConfigDebugger implements ApplicationRunner {

    private static final Logger log =
            LoggerFactory.getLogger(OAuthConfigDebugger.class);

    @Value("${spring.security.oauth2.client.registration.google.client-id:NOT_CONFIGURED}")
    private String clientId;

    @Value("${spring.security.oauth2.client.registration.google.client-secret:NOT_CONFIGURED}")
    private String clientSecret;

    @Override
    public void run(ApplicationArguments args) {

        log.info("========== GOOGLE OAUTH CONFIG DEBUG ==========");

        log.info("Client ID configured: {}",
                clientId != null
                        && !clientId.isBlank()
                        && !clientId.contains("${")
                        && !clientId.equals("NOT_CONFIGURED"));

        if (clientId != null && clientId.contains("@")) {
            log.info("Client ID appears to be an unresolved placeholder");
        } else if (clientId != null && clientId.endsWith(".apps.googleusercontent.com")) {
            log.info("Client ID format looks valid");
        } else {
            log.warn("Client ID is missing or has an unexpected format");
        }

        log.info("Client Secret configured: {}",
                clientSecret != null
                        && !clientSecret.isBlank()
                        && !clientSecret.contains("${")
                        && !clientSecret.equals("NOT_CONFIGURED"));

        log.info("================================================");
    }
}
