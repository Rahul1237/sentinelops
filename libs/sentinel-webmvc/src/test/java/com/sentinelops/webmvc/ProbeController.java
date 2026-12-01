package com.sentinelops.webmvc;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@RestController
class ProbeController {

    @GetMapping("/probe")
    Map<String, String> probe() {
        return Map.of("ok", "true");
    }

    @PostMapping("/probe")
    Map<String, String> create(@Valid @RequestBody ProbeRequest request) {
        return Map.of("name", request.name());
    }

    record ProbeRequest(@NotBlank String name) {
    }
}
