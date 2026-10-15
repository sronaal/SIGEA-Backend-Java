package com.sigea.common.exception;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;

/** Test-only endpoints exercising the central error contract via a real MVC dispatch. */
@RestController
@RequestMapping("/_fixture")
public class FixtureController {

    @PostMapping("/validation")
    void validate(@Valid @RequestBody FixturePayload payload) {
    }

    @GetMapping("/boom")
    void boom() {
        throw new IllegalStateException(
                "internal detail: db=mysql://app:secret@db-host:3306; token=abc123");
    }

    record FixturePayload(@NotBlank String name) {
    }

}
