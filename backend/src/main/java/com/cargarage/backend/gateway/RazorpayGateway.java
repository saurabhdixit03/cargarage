package com.cargarage.backend.gateway;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.MediaType;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.net.http.HttpClient;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.time.Duration;
import java.util.HexFormat;
import java.util.Map;

// Razorpay's REST API: orders, refunds and the payment signature check.
// Requests use HTTP Basic auth with the key id and key secret, which come from environment variables.
@Component
public class RazorpayGateway implements PaymentGateway {

    private static final ParameterizedTypeReference<Map<String, Object>> JSON_OBJECT =
            new ParameterizedTypeReference<>() {
            };

    private final String keyId;
    private final String keySecret;
    private final RestClient restClient;

    public RazorpayGateway(@Value("${app.razorpay.key-id}") String keyId,
                           @Value("${app.razorpay.key-secret}") String keySecret,
                           @Value("${app.razorpay.base-url}") String baseUrl) {
        this.keyId = keyId;
        this.keySecret = keySecret;

        // Never wait forever on the provider: a booking request is waiting on this call
        HttpClient httpClient = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build();
        JdkClientHttpRequestFactory requestFactory = new JdkClientHttpRequestFactory(httpClient);
        requestFactory.setReadTimeout(Duration.ofSeconds(15));

        this.restClient = RestClient.builder()
                .baseUrl(baseUrl)
                .requestFactory(requestFactory)
                .defaultHeaders(headers -> headers.setBasicAuth(keyId, keySecret))
                .build();
    }

    @Override
    public boolean isConfigured() {
        return !keyId.isBlank() && !keySecret.isBlank();
    }

    @Override
    public String publicKey() {
        return keyId;
    }

    // Amounts are in paise (Rs 5,000 is 500000); the receipt is our own reference for the order
    @Override
    public String createOrder(long amountInPaise, String receipt) {
        return idOf(post("/orders", Map.of("amount", amountInPaise, "currency", "INR", "receipt", receipt)));
    }

    // Razorpay signs "orderId|paymentId" with our key secret (HMAC-SHA256, hex). Only Razorpay and
    // this server know the secret, so a matching signature can't have been made up by the browser.
    @Override
    public boolean isAuthentic(String orderId, String paymentId, String signature) {
        if (!isConfigured()) {
            return false;
        }
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(keySecret.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
            String expected = HexFormat.of()
                    .formatHex(mac.doFinal((orderId + "|" + paymentId).getBytes(StandardCharsets.UTF_8)));
            // Constant-time comparison: the time taken doesn't reveal how much of a forged signature was right
            return MessageDigest.isEqual(expected.getBytes(StandardCharsets.UTF_8),
                    signature.getBytes(StandardCharsets.UTF_8));
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("HMAC-SHA256 is not available", e);
        }
    }

    @Override
    public String refund(String paymentId, long amountInPaise) {
        return idOf(post("/payments/" + paymentId + "/refund", Map.of("amount", amountInPaise)));
    }

    private Map<String, Object> post(String path, Map<String, Object> body) {
        try {
            return restClient.post()
                    .uri(path)
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(body)
                    .retrieve()
                    .body(JSON_OBJECT);
        } catch (RestClientResponseException e) {
            // Razorpay explains the problem in the response body. It never contains our secret.
            throw new PaymentGatewayException("Razorpay answered " + e.getStatusCode() + " to " + path + ": "
                    + e.getResponseBodyAsString(), e);
        } catch (RestClientException e) {
            throw new PaymentGatewayException("Couldn't reach Razorpay for " + path, e);
        }
    }

    private static String idOf(Map<String, Object> response) {
        if (response == null || !(response.get("id") instanceof String id)) {
            throw new PaymentGatewayException("Razorpay's answer had no id", null);
        }
        return id;
    }
}
