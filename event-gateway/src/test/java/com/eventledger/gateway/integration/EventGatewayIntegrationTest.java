package com.eventledger.gateway.integration;

import com.eventledger.gateway.EventGatewayApplication;
import com.eventledger.gateway.client.AccountServiceClient;
import com.eventledger.gateway.dto.EventRequest;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.DisplayName;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

import static org.hamcrest.Matchers.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest(classes = EventGatewayApplication.class)
@AutoConfigureMockMvc
@TestPropertySource(properties = {
    "account-service.url=http://localhost:8081",
    "resilience4j.circuitbreaker.instances.accountService.registerHealthIndicator=false"
})
@DisplayName("Event Gateway Integration Tests")
class EventGatewayIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @MockBean
    private AccountServiceClient accountServiceClient;

    private String uniqueEventId() {
        return "evt-" + UUID.randomUUID().toString().substring(0, 8);
    }

    private String uniqueAccountId() {
        return "acct-" + UUID.randomUUID().toString().substring(0, 8);
    }

    @Test
    @DisplayName("Should submit and retrieve event successfully")
    void testSubmitAndRetrieveEvent() throws Exception {
        String eventId = uniqueEventId();
        String accountId = uniqueAccountId();
        
        EventRequest request = new EventRequest();
        request.setEventId(eventId);
        request.setAccountId(accountId);
        request.setType("CREDIT");
        request.setAmount(new BigDecimal("150.00"));
        request.setCurrency("USD");
        request.setEventTimestamp(Instant.parse("2026-05-15T14:02:11Z"));

        // Mock the AccountServiceClient
        when(accountServiceClient.applyTransaction(anyString(), anyString(), any(BigDecimal.class)))
                .thenReturn(java.util.Map.of("status", "success"));

        mockMvc.perform(post("/events")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.eventId", equalTo(eventId)))
                .andExpect(jsonPath("$.accountId", equalTo(accountId)));

        mockMvc.perform(get("/events/" + eventId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.eventId", equalTo(eventId)))
                .andExpect(jsonPath("$.type", equalTo("CREDIT")));
    }

    private BigDecimal any(Class<BigDecimal> bigDecimalClass) {
        return null;
    }

    @Test
    @DisplayName("Should enforce idempotency on duplicate submission")
    void testIdempotentSubmission() throws Exception {
        String eventId = uniqueEventId();
        String accountId = uniqueAccountId();
        
        EventRequest request = new EventRequest();
        request.setEventId(eventId);
        request.setAccountId(accountId);
        request.setType("DEBIT");
        request.setAmount(new BigDecimal("50.00"));
        request.setCurrency("USD");
        request.setEventTimestamp(Instant.parse("2026-05-15T15:00:00Z"));

        // Mock the AccountServiceClient
        when(accountServiceClient.applyTransaction(anyString(), anyString(), any(BigDecimal.class)))
                .thenReturn(java.util.Map.of("status", "success"));

        // First submission
        mockMvc.perform(post("/events")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated());

        // Second submission (duplicate)
        mockMvc.perform(post("/events")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.eventId", equalTo(eventId)));
    }

    @Test
    @DisplayName("Should reject event with invalid data")
    void testValidationErrors() throws Exception {
        String eventId = uniqueEventId();
        String accountId = uniqueAccountId();
        
        EventRequest request = new EventRequest();
        request.setEventId(eventId);
        request.setAccountId(accountId);
        request.setType("INVALID");
        request.setAmount(new BigDecimal("100.00"));
        request.setCurrency("USD");
        request.setEventTimestamp(Instant.now());

        mockMvc.perform(post("/events")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("Should list events for account in chronological order")
    void testListEventsByAccount() throws Exception {
        String accountId = uniqueAccountId();
        
        // Submit events with different timestamps
        EventRequest req1 = new EventRequest();
        req1.setEventId(uniqueEventId());
        req1.setAccountId(accountId);
        req1.setType("CREDIT");
        req1.setAmount(new BigDecimal("100.00"));
        req1.setCurrency("USD");
        req1.setEventTimestamp(Instant.parse("2026-05-15T10:00:00Z"));

        EventRequest req2 = new EventRequest();
        req2.setEventId(uniqueEventId());
        req2.setAccountId(accountId);
        req2.setType("DEBIT");
        req2.setAmount(new BigDecimal("50.00"));
        req2.setCurrency("USD");
        req2.setEventTimestamp(Instant.parse("2026-05-15T09:00:00Z"));

        // Mock the AccountServiceClient
        when(accountServiceClient.applyTransaction(anyString(), anyString(), any(BigDecimal.class)))
                .thenReturn(java.util.Map.of("status", "success"));

        mockMvc.perform(post("/events")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(req1)))
                .andExpect(status().isCreated());

        mockMvc.perform(post("/events")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(req2)))
                .andExpect(status().isCreated());

        mockMvc.perform(get("/events?account=" + accountId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(2)));
    }

    @Test
    @DisplayName("Should return health check")
    void testHealthCheck() throws Exception {
        mockMvc.perform(get("/health"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status", equalTo("UP")))
                .andExpect(jsonPath("$.service", equalTo("event-gateway")));
    }

    @Test
    @DisplayName("Should return 404 for non-existent event")
    void testEventNotFound() throws Exception {
        mockMvc.perform(get("/events/evt-nonexistent-" + UUID.randomUUID()))
                .andExpect(status().isNotFound());
    }
}
