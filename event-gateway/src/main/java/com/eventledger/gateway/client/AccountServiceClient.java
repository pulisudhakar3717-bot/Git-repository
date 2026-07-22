package com.eventledger.gateway.client;

import com.fasterxml.jackson.databind.ObjectMapper;
import io.github.resilience4j.circuitbreaker.annotation.CircuitBreaker;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.math.BigDecimal;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.HashMap;
import java.util.Map;

@Component
public class AccountServiceClient {
    private static final Logger logger = LoggerFactory.getLogger(AccountServiceClient.class);
    
    private final HttpClient httpClient;
    private final String accountServiceUrl;
    private final ObjectMapper objectMapper;

    public AccountServiceClient(@Value("${account-service.url:http://localhost:8081}") String accountServiceUrl) {
        this.accountServiceUrl = accountServiceUrl;
        this.httpClient = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(5))
                .build();
        this.objectMapper = new ObjectMapper();
    }

    @CircuitBreaker(name = "accountService", fallbackMethod = "applyTransactionFallback")
    public Map<String, Object> applyTransaction(String accountId, String type, BigDecimal amount) {
        String traceId = MDC.get("traceId");
        logger.info("Calling Account Service for transaction", 
                Map.of("traceId", traceId, "accountId", accountId, "type", type, "amount", amount));

        try {
            Map<String, String> body = new HashMap<>();
            body.put("type", type);
            body.put("amount", amount.toPlainString());

            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create(accountServiceUrl + "/accounts/" + accountId + "/transactions"))
                    .header("Content-Type", "application/json")
                    .header("X-Trace-ID", traceId != null ? traceId : "unknown")
                    .timeout(Duration.ofSeconds(5))
                    .POST(HttpRequest.BodyPublishers.ofString(objectMapper.writeValueAsString(body)))
                    .build();

            HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
            
            if (response.statusCode() >= 200 && response.statusCode() < 300) {
                logger.info("Account Service transaction successful", Map.of("traceId", traceId, "accountId", accountId));
                return Map.of("success", true, "statusCode", response.statusCode());
            } else {
                logger.error("Account Service returned error", 
                        Map.of("traceId", traceId, "statusCode", response.statusCode(), "body", response.body()));
                throw new AccountServiceException("Account Service error: " + response.statusCode());
            }
        } catch (IOException | InterruptedException e) {
            logger.error("Error calling Account Service", Map.of("traceId", traceId, "error", e.getMessage()));
            throw new AccountServiceException("Failed to call Account Service: " + e.getMessage(), e);
        }
    }

    public Map<String, Object> applyTransactionFallback(String accountId, String type, BigDecimal amount, Exception ex) {
        String traceId = MDC.get("traceId");
        logger.error("Circuit breaker fallback triggered for Account Service", 
                Map.of("traceId", traceId, "accountId", accountId, "error", ex.getMessage()));
        throw new AccountServiceException("Account Service unavailable - circuit breaker open");
    }

    public static class AccountServiceException extends RuntimeException {
        public AccountServiceException(String message) {
            super(message);
        }

        public AccountServiceException(String message, Throwable cause) {
            super(message, cause);
        }
    }
}
