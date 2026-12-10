package tn.esprit.greencity.operations.controller;

import java.util.Map;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class HelloController {

    @GetMapping("/hello")
    public Map<String, Object> hello() {
        return Map.of(
                "service", "ms3-field-operations",
                "status", "UP",
                "message", "Hello World from MS3 — Field Operations & Maintenance!"
        );
    }
}
