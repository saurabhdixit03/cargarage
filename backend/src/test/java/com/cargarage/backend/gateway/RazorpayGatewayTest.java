package com.cargarage.backend.gateway;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class RazorpayGatewayTest {

    private static final String ORDER_ID = "order_RkZ1p2bA3cD4eF";
    private static final String PAYMENT_ID = "pay_RkZ2q3cB4dE5fG";
    // HMAC-SHA256 of "order_RkZ1p2bA3cD4eF|pay_RkZ2q3cB4dE5fG" with the key "test_key_secret", worked out separately
    private static final String SIGNATURE = "e488a49c47ba964551ad90440428d32f0637137862878c980d74d34260c5a552";

    private final RazorpayGateway gateway =
            new RazorpayGateway("rzp_test_key", "test_key_secret", "https://api.razorpay.com/v1");

    @Test
    @DisplayName("A signature made with the key secret for this order and payment is accepted")
    void genuineSignature() {
        assertThat(gateway.isAuthentic(ORDER_ID, PAYMENT_ID, SIGNATURE)).isTrue();
    }

    @Test
    @DisplayName("The same signature for another payment, or a changed signature, is refused")
    void forgedSignatures() {
        assertThat(gateway.isAuthentic(ORDER_ID, "pay_SomeoneElse", SIGNATURE)).isFalse();
        assertThat(gateway.isAuthentic(ORDER_ID, PAYMENT_ID, SIGNATURE.replace('e', 'f'))).isFalse();
    }

    @Test
    @DisplayName("Without keys, online payments are off and nothing is accepted")
    void withoutKeys() {
        RazorpayGateway unconfigured = new RazorpayGateway("", "", "https://api.razorpay.com/v1");

        assertThat(unconfigured.isConfigured()).isFalse();
        assertThat(unconfigured.isAuthentic(ORDER_ID, PAYMENT_ID, SIGNATURE)).isFalse();
    }
}
