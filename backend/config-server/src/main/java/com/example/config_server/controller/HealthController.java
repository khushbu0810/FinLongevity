package com.example.config_server.controller;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@RestController
public class HealthController {

    @GetMapping("/health")
    public Map<String, String> health() {
        return Map.of(
                "service", "config-server",
                "status", "UP",
                "message", "FinLongevity Config Server Service is running"
        );
    }
}