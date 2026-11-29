package com.cargarage.backend.controller;

import com.cargarage.backend.dto.response.AdminCustomerDetailResponse;
import com.cargarage.backend.dto.response.AdminCustomerResponse;
import com.cargarage.backend.service.AdminCustomerService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

// Read-only. SecurityConfig already limits /api/admin/** to ADMIN tokens.
@RestController
@RequestMapping("/api/admin/customers")
@RequiredArgsConstructor
public class AdminCustomerController {

    private final AdminCustomerService adminCustomerService;

    @GetMapping
    public List<AdminCustomerResponse> list() {
        return adminCustomerService.list();
    }

    @GetMapping("/{customerId}")
    public AdminCustomerDetailResponse get(@PathVariable Long customerId) {
        return adminCustomerService.get(customerId);
    }
}
