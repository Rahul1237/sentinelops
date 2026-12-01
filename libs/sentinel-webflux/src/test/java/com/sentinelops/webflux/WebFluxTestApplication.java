package com.sentinelops.webflux;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@SpringBootApplication
public class WebFluxTestApplication {

    public static void main(String[] args) {
        SpringApplication.run(WebFluxTestApplication.class, args);
    }

    @RestController
    static class ProbeController {

        @GetMapping("/probe")
        Map<String, String> probe() {
            return Map.of("ok", "true");
        }
    }
}
