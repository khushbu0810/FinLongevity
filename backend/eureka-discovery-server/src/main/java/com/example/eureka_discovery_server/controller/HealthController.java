package com.example.eureka_discovery_server.controller;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@RestController
public class HealthController {

    @GetMapping("/health")
    public Map<String, String> health() {
        return Map.of(
                "service", "eureka-discovery-server",
                "status", "UP",
                "message", "FinLongevity Eureka Discovery Server Service is running"
        );
    }
}