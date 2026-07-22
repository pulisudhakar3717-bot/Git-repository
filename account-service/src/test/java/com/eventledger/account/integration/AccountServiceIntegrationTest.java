package com.eventledger.account.integration;

import com.eventledger.account.AccountServiceApplication;
import com.eventledger.account.dto.TransactionRequest;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.DisplayName;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.util.UUID;

import static org.hamcrest.Matchers.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest(classes = AccountServiceApplication.class)
@AutoConfigureMockMvc
@DisplayName("Account Service Integration Tests")
class AccountServiceIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    private String uniqueAccountId() {
        return "acct-" + UUID.randomUUID().toString().substring(0, 8);
    }

    @Test
    @DisplayName("Should apply credit transaction successfully")
    void testApplyCreditTransaction() throws Exception {
        String accountId = uniqueAccountId();
        
        TransactionRequest request = new TransactionRequest();
        request.setType("CREDIT");
        request.setAmount(new BigDecimal("100.00"));

        mockMvc.perform(post("/accounts/" + accountId + "/transactions")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk());

        mockMvc.perform(get("/accounts/" + accountId + "/balance"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.balance").exists());
    }

    @Test
    @DisplayName("Should apply multiple transactions in sequence")
    void testMultipleTransactions() throws Exception {
        String accountId = uniqueAccountId();
        
        TransactionRequest credit = new TransactionRequest();
        credit.setType("CREDIT");
        credit.setAmount(new BigDecimal("200.00"));

        TransactionRequest debit = new TransactionRequest();
        debit.setType("DEBIT");
        debit.setAmount(new BigDecimal("50.00"));

        mockMvc.perform(post("/accounts/" + accountId + "/transactions")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(credit)))
                .andExpect(status().isOk());

        mockMvc.perform(post("/accounts/" + accountId + "/transactions")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(debit)))
                .andExpect(status().isOk());

        mockMvc.perform(get("/accounts/" + accountId + "/balance"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.balance").exists());
    }

    @Test
    @DisplayName("Should validate transaction type")
    void testInvalidTransactionType() throws Exception {
        String accountId = uniqueAccountId();
        
        TransactionRequest request = new TransactionRequest();
        request.setType("INVALID");
        request.setAmount(new BigDecimal("100.00"));

        mockMvc.perform(post("/accounts/" + accountId + "/transactions")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("Should get account details")
    void testGetAccountDetails() throws Exception {
        String accountId = uniqueAccountId();
        
        TransactionRequest request = new TransactionRequest();
        request.setType("CREDIT");
        request.setAmount(new BigDecimal("150.00"));

        mockMvc.perform(post("/accounts/" + accountId + "/transactions")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk());

        mockMvc.perform(get("/accounts/" + accountId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.accountId", equalTo(accountId)))
                .andExpect(jsonPath("$.balance").exists());
    }

    @Test
    @DisplayName("Should return health check")
    void testHealthCheck() throws Exception {
        mockMvc.perform(get("/health"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status", equalTo("UP")))
                .andExpect(jsonPath("$.service", equalTo("account-service")));
    }

    @Test
    @DisplayName("Should return 404 for non-existent account")
    void testGetNonExistentAccount() throws Exception {
        mockMvc.perform(get("/accounts/acct-nonexistent-" + UUID.randomUUID()))
                .andExpect(status().isNotFound());
    }
}
