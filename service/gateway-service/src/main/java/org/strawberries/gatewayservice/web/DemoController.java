package org.strawberries.gatewayservice.web;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@RestController
public class DemoController {

    @GetMapping("/demo")
    public Map<String, String> demo() {
        return Map.of(
                "service", "gateway-service",
                "message", "Strawberries CI/CD demo",
                "version", "v3"
        );
    }
}
