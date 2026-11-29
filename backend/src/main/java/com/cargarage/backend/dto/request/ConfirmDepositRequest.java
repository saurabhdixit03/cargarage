package com.cargarage.backend.dto.request;

import jakarta.validation.constraints.NotBlank;

// What the payment window gives the browser after a successful payment. The server checks the
// signature before believing any of it.
public record ConfirmDepositRequest(

        @NotBlank(message = "Order id is required")
        String orderId,

        @NotBlank(message = "Payment id is required")
        String paymentId,

        @NotBlank(message = "Signature is required")
        String signature
) {
}
