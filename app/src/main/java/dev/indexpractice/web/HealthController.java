package dev.indexpractice.web;

import java.util.LinkedHashMap;
import java.util.Map;

import dev.indexpractice.lab.LabService;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

/** Used by the lab tools to wait until the shop is up. */
@RestController
public class HealthController {
    private final LabService lab;

    public HealthController(LabService lab) {
        this.lab = lab;
    }

    @GetMapping("/health")
    public Map<String, Object> health() {
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("status", "up");
        out.put("scale", lab.scale());
        return out;
    }
}
