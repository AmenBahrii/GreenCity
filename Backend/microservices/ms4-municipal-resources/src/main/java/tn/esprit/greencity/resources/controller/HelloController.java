package tn.esprit.greencity.resources.controller;

import java.util.Map;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class HelloController {

    @GetMapping("/hello")
    public Map<String, Object> hello() {
        return Map.of(
                "service", "ms4-municipal-resources",
                "status", "UP",
                "message", "Hello World from MS4 — Municipal Resources & Environment!"
        );
    }
}
