package com.cargarage.backend.controller;

import com.cargarage.backend.dto.response.AdminStatsResponse;
import com.cargarage.backend.service.AdminStatsService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

// The dashboard numbers. SecurityConfig already limits /api/admin/** to ADMIN tokens.
@RestController
@RequestMapping("/api/admin/stats")
@RequiredArgsConstructor
public class AdminStatsController {

    private final AdminStatsService adminStatsService;

    @GetMapping
    public AdminStatsResponse stats() {
        return adminStatsService.stats();
    }
}
