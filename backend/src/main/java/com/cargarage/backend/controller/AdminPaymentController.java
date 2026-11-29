package com.cargarage.backend.controller;

import com.cargarage.backend.dto.request.RecordPaymentRequest;
import com.cargarage.backend.dto.response.AdminAppointmentResponse;
import com.cargarage.backend.service.PaymentService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

// Payments the staff take at the studio. SecurityConfig already limits /api/admin/** to ADMIN tokens.
@RestController
@RequestMapping("/api/admin/appointments/{appointmentId}/payments")
@RequiredArgsConstructor
public class AdminPaymentController {

    private final PaymentService paymentService;

    // POST {"method": "UPI"} records the booking's whole balance as paid and returns the updated booking
    @PostMapping
    public AdminAppointmentResponse recordStudioPayment(@PathVariable Long appointmentId,
                                                        @Valid @RequestBody RecordPaymentRequest request) {
        return paymentService.recordStudioPayment(appointmentId, request.method());
    }
}
