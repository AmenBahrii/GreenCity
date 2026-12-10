package tn.esprit.greencity.hr.controller;

import java.util.Map;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class HelloController {

    @GetMapping("/hello")
    public Map<String, Object> hello() {
        return Map.of(
                "service", "ms2-human-resources",
                "status", "UP",
                "message", "Hello World from MS2 — Human Resources Management!"
        );
    }
}
