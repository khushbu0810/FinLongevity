package com.example.goal_service.controller;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@RestController
public class HealthController {

    @GetMapping("/health")
    public Map<String, String> health() {
        return Map.of(
                "service", "goal-service",
                "status", "UP",
                "message", "FinLongevity Goal Service is running"
        );
    }
}