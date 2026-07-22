package com.eventledger.account.controller;

import com.eventledger.account.dto.TransactionRequest;
import com.eventledger.account.exception.ValidationException;
import com.eventledger.account.model.Account;
import com.eventledger.account.model.Transaction;
import com.eventledger.account.service.AccountService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import jakarta.servlet.http.HttpServletRequest;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/accounts")
public class AccountController {
    private static final Logger logger = LoggerFactory.getLogger(AccountController.class);
    
    private final AccountService accountService;

    public AccountController(AccountService accountService) {
        this.accountService = accountService;
    }

    @PostMapping("/{accountId}/transactions")
    public ResponseEntity<Void> applyTransaction(
            @PathVariable String accountId,
            @RequestBody TransactionRequest request,
            HttpServletRequest httpRequest) {
        String traceId = httpRequest.getHeader("X-Trace-ID");
        if (traceId != null) {
            MDC.put("traceId", traceId);
        }
        MDC.put("serviceName", "account-service");
        
        try {
            logger.info("Transaction request received", 
                    Map.of("accountId", accountId, "type", request.getType()));
            accountService.applyTransaction(accountId, request);
            return ResponseEntity.ok().build();
        } catch (ValidationException e) {
            logger.error("Validation error in transaction", Map.of("error", e.getMessage()));
            return ResponseEntity.badRequest().build();
        } finally {
            MDC.clear();
        }
    }

    @GetMapping("/{accountId}/balance")
    public ResponseEntity<Map<String, Object>> getBalance(
            @PathVariable String accountId,
            HttpServletRequest httpRequest) {
        String traceId = httpRequest.getHeader("X-Trace-ID");
        if (traceId != null) {
            MDC.put("traceId", traceId);
        }
        MDC.put("serviceName", "account-service");
        
        try {
            logger.debug("Balance request", Map.of("accountId", accountId));
            BigDecimal balance = accountService.getBalance(accountId);
            return ResponseEntity.ok(Map.of("accountId", accountId, "balance", balance));
        } finally {
            MDC.clear();
        }
    }

    @GetMapping("/{accountId}")
    public ResponseEntity<Map<String, Object>> getAccount(
            @PathVariable String accountId,
            HttpServletRequest httpRequest) {
        String traceId = httpRequest.getHeader("X-Trace-ID");
        if (traceId != null) {
            MDC.put("traceId", traceId);
        }
        MDC.put("serviceName", "account-service");
        
        try {
            logger.debug("Account details request", Map.of("accountId", accountId));
            Account account = accountService.getAccount(accountId);
            List<Transaction> transactions = accountService.getTransactionHistory(accountId).stream().limit(10).toList();
            
            return ResponseEntity.ok(Map.of(
                    "accountId", account.getAccountId(),
                    "balance", account.getBalance(),
                    "createdAt", account.getCreatedAt(),
                    "recentTransactions", transactions.size()
            ));
        } catch (ValidationException e) {
            logger.warn("Account not found", Map.of("accountId", accountId));
            return ResponseEntity.notFound().build();
        } finally {
            MDC.clear();
        }
    }

    @GetMapping("/health")
    public ResponseEntity<Map<String, String>> health() {
        logger.debug("Health check request");
        return ResponseEntity.ok(Map.of("status", "UP", "service", "account-service"));
    }
}
