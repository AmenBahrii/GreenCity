package tn.esprit.greencity.citizen.controller;

import java.util.Map;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class HelloController {

    @GetMapping("/hello")
    public Map<String, Object> hello() {
        return Map.of(
                "service", "ms1-citizen-complaint",
                "status", "UP",
                "message", "Hello World from MS1 — Citizen & Complaint Management!"
        );
    }

    @GetMapping("/api/v1/complaints")
    public Map<String, Object> getComplaints() {
        return Map.of(
                "service", "ms1-citizen-complaint",
                "status", "UP",
                "complaints", java.util.List.of()
        );
    }
}
