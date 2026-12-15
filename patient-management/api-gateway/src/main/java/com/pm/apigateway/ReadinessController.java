package com.pm.apigateway;

import org.springframework.web.bind.annotation.*;

@RestController
public class ReadinessController {
    @GetMapping("/ready")
    public String ready() { return "ready"; }
}
