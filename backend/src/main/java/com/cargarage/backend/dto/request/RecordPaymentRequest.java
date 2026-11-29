package com.cargarage.backend.dto.request;

import com.cargarage.backend.entity.enums.PaymentMethod;
import jakarta.validation.constraints.NotNull;

// Only the method: the server works out the amount from what the booking still owes
public record RecordPaymentRequest(

        @NotNull(message = "Payment method is required")
        PaymentMethod method
) {
}
