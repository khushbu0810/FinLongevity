
package com.example.identity_service.service;

import com.example.identity_service.entity.AppUser;
import com.example.identity_service.enums.AuthProvider;
import com.example.identity_service.enums.Role;
import com.example.identity_service.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.core.oidc.user.OidcUser;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.Locale;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class GoogleOAuthUserService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;

    @Transactional
    public AppUser findOrCreateGoogleUser(OidcUser oidcUser) {

        String googleSubject = oidcUser.getSubject();
        String email = oidcUser.getEmail();
        String fullName = oidcUser.getFullName();

        if (googleSubject == null || googleSubject.isBlank()
                || email == null || email.isBlank()) {
            throw new ResponseStatusException(
                    HttpStatus.UNAUTHORIZED,
                    "Google account did not provide required identity information"
            );
        }

        if (!Boolean.TRUE.equals(oidcUser.getEmailVerified())) {
            throw new ResponseStatusException(
                    HttpStatus.UNAUTHORIZED,
                    "Google email is not verified"
            );
        }

        email = email.trim().toLowerCase(Locale.ROOT);

        // Existing Google account
        var existingGoogleUser =
                userRepository.findByGoogleSubject(googleSubject);

        if (existingGoogleUser.isPresent()) {
            return existingGoogleUser.get();
        }

        // Do not automatically link an existing local account
        if (userRepository.existsByEmail(email)) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "An account with this email already exists. Please sign in using your existing login method."
            );
        }

        // Generate an unknown password for Google-only accounts
        String randomPassword = UUID.randomUUID()
                + UUID.randomUUID().toString();

        AppUser user = new AppUser(
                fullName != null && !fullName.isBlank()
                        ? fullName
                        : email.substring(0, email.indexOf('@')),
                email,
                passwordEncoder.encode(randomPassword),
                Role.CUSTOMER
        );

        user.setGoogleSubject(googleSubject);
        user.setAuthProvider(AuthProvider.GOOGLE);

        return userRepository.save(user);
    }
}
