package com.cargarage.backend.gateway;

// The payment provider refused a request or couldn't be reached. Becomes HTTP 502.
public class PaymentGatewayException extends RuntimeException {

    public PaymentGatewayException(String message, Throwable cause) {
        super(message, cause);
    }
}
