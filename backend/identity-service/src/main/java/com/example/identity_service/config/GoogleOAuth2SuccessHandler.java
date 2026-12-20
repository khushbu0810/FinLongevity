
package com.example.identity_service.config;

import com.example.identity_service.entity.AppUser;
import com.example.identity_service.service.GoogleOAuthUserService;
import com.example.identity_service.service.OAuthLoginCodeService;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.core.Authentication;
import org.springframework.security.oauth2.core.oidc.user.OidcUser;
import org.springframework.security.web.authentication.AuthenticationSuccessHandler;
import org.springframework.stereotype.Component;
import org.springframework.web.util.UriComponentsBuilder;

import java.io.IOException;

@Component
@RequiredArgsConstructor
public class GoogleOAuth2SuccessHandler
        implements AuthenticationSuccessHandler {

    private final GoogleOAuthUserService googleOAuthUserService;
    private final OAuthLoginCodeService oauthLoginCodeService;

//    @Value("${app.frontend.base-url:https://finlongivity-60ahead.netlify.app/}")
    @Value("${app.frontend.base-url:http://localhost:4200/}")
    private String frontendBaseUrl;

    @Override
    public void onAuthenticationSuccess(
            HttpServletRequest request,
            HttpServletResponse response,
            Authentication authentication
    ) throws IOException, ServletException {

        if (!(authentication.getPrincipal() instanceof OidcUser oidcUser)) {
            response.sendError(
                    HttpServletResponse.SC_UNAUTHORIZED,
                    "Google authentication did not return an OpenID user"
            );
            return;
        }

        AppUser user = googleOAuthUserService.findOrCreateGoogleUser(oidcUser);

        String code = oauthLoginCodeService.createLoginCode(user.getId());

        // Redirect Angular with a temporary code, never with the JWT.
        String redirectUrl = UriComponentsBuilder
                .fromUriString(frontendBaseUrl)
                .path("/oauth/callback")
                .queryParam("code", code)
                .build()
                .toUriString();

        response.sendRedirect(redirectUrl);
    }
}
