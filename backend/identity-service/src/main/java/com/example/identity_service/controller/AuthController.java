package com.example.identity_service.controller;

import com.example.identity_service.dto.*;
import com.example.identity_service.service.AuthService;
import jakarta.validation.Valid;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

@RestController
@RequestMapping("/auth")
public class AuthController {

    private final AuthService authService;
    // Inside AuthController
    private static final Logger log =
            LoggerFactory.getLogger(AuthController.class);

    public AuthController(AuthService authService) {
        this.authService = authService;
    }

    @PostMapping("/register")
    @ResponseStatus(HttpStatus.CREATED)
    public UserResponse register(@Valid @RequestBody RegisterRequest request) {
        return authService.register(request);
    }

    @PostMapping("/login")
    public AuthResponse login(@Valid @RequestBody LoginRequest request) {
        return authService.login(request);
    }



    @PostMapping("/oauth/exchange")
    public AuthResponse exchangeGoogleLoginCode(
            @Valid @RequestBody OAuthExchangeRequest request) {

        log.info("========== OAUTH EXCHANGE CONTROLLER ==========");
        log.info("OAuth exchange controller reached successfully");
        log.info("Authorization code present: {}",
                request.code() != null && !request.code().isBlank());

        AuthResponse response =
                authService.exchangeGoogleLoginCode(request.code());

        log.info("OAuth exchange service completed successfully");
        log.info("================================================");

        return response;
    }
}
