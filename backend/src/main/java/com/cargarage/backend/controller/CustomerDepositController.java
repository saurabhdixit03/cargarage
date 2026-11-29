package com.cargarage.backend.controller;

import com.cargarage.backend.dto.request.ConfirmDepositRequest;
import com.cargarage.backend.dto.response.AppointmentResponse;
import com.cargarage.backend.dto.response.DepositOrderResponse;
import com.cargarage.backend.security.CurrentUserId;
import com.cargarage.backend.service.PaymentService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

// Paying a booking's deposit online, in two steps: get an order, then confirm the payment made for it
@RestController
@RequestMapping("/api/customers/me/appointments/{appointmentId}/deposit")
@RequiredArgsConstructor
public class CustomerDepositController {

    private final PaymentService paymentService;

    @PostMapping("/order")
    public DepositOrderResponse createOrder(@CurrentUserId Long customerId, @PathVariable Long appointmentId) {
        return paymentService.createDepositOrder(customerId, appointmentId);
    }

    @PostMapping("/confirm")
    public AppointmentResponse confirm(@CurrentUserId Long customerId,
                                       @PathVariable Long appointmentId,
                                       @Valid @RequestBody ConfirmDepositRequest request) {
        return paymentService.confirmDeposit(customerId, appointmentId, request);
    }
}
