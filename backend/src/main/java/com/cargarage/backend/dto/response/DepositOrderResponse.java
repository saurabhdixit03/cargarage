package com.cargarage.backend.dto.response;

// Everything the browser needs to open the payment window for a deposit.
// keyId is the gateway's public key; amount is in paise (Rs 5,000 is 500000).
public record DepositOrderResponse(
        String keyId,
        String orderId,
        long amount,
        String currency,
        String name,     // the customer's details, filled in for them in the payment window
        String email,
        String contact
) {
}
