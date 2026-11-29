package com.cargarage.backend.gateway;

// What the app needs from an online payment provider. Services use this interface, so tests can
// replace it, and the provider could change without touching any business code.
public interface PaymentGateway {

    // False when no keys are set (for example on a developer's machine). Online payments are then off.
    boolean isConfigured();

    // The public key the browser's payment window needs. Not a secret.
    String publicKey();

    // Creates an order for this many paise and returns its id
    String createOrder(long amountInPaise, String receipt);

    // True only if the signature proves the provider confirmed this payment for this order
    boolean isAuthentic(String orderId, String paymentId, String signature);

    // Gives the money back to the customer and returns the refund's id
    String refund(String paymentId, long amountInPaise);
}
