package com.eventledger.account.service;

import com.eventledger.account.dto.TransactionRequest;
import com.eventledger.account.exception.ValidationException;
import com.eventledger.account.model.Account;
import com.eventledger.account.model.Transaction;
import com.eventledger.account.repository.AccountRepository;
import com.eventledger.account.repository.TransactionRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.Optional;

@Service
public class AccountService {
    private static final Logger logger = LoggerFactory.getLogger(AccountService.class);
    
    private final AccountRepository accountRepository;
    private final TransactionRepository transactionRepository;

    public AccountService(AccountRepository accountRepository, TransactionRepository transactionRepository) {
        this.accountRepository = accountRepository;
        this.transactionRepository = transactionRepository;
    }

    @Transactional
    public void applyTransaction(String accountId, TransactionRequest request) {
        var ref = new Object() {
            String traceId = MDC.get("traceId");
        };
        if (ref.traceId == null) {
            ref.traceId = "no-trace";
        }
        logger.info("Applying transaction", 
                Map.of("traceId", ref.traceId, "accountId", accountId, "type", request.getType(), "amount", request.getAmount()));

        // Validate request
        if (request.getType() == null || !request.getType().matches("CREDIT|DEBIT")) {
            throw new ValidationException("type must be CREDIT or DEBIT");
        }
        if (request.getAmount() == null || request.getAmount().signum() <= 0) {
            throw new ValidationException("amount must be greater than 0");
        }

        // Get or create account
        Optional<Account> existingAccount = accountRepository.findByAccountId(accountId);
        Account account = existingAccount.orElseGet(() -> {
            logger.info("Creating new account", Map.of("traceId", ref.traceId, "accountId", accountId));
            return accountRepository.save(new Account(accountId));
        });

        // Calculate new balance
        BigDecimal newBalance = account.getBalance();
        if ("CREDIT".equals(request.getType())) {
            newBalance = newBalance.add(request.getAmount());
        } else if ("DEBIT".equals(request.getType())) {
            newBalance = newBalance.subtract(request.getAmount());
        }

        // Update account balance
        account.setBalance(newBalance);
        account.setUpdatedAt(java.time.Instant.now());
        accountRepository.save(account);

        // Record transaction
        Transaction transaction = new Transaction(accountId, request.getType(), request.getAmount(), newBalance);
        transactionRepository.save(transaction);

        logger.info("Transaction applied successfully",
                Map.of("traceId", ref.traceId, "accountId", accountId, "newBalance", newBalance));
    }

    public BigDecimal getBalance(String accountId) {
        logger.debug("Getting balance for account", Map.of("accountId", accountId));
        Optional<Account> account = accountRepository.findByAccountId(accountId);
        return account.map(Account::getBalance).orElse(BigDecimal.ZERO);
    }

    public Account getAccount(String accountId) {
        logger.debug("Getting account details", Map.of("accountId", accountId));
        Optional<Account> account = accountRepository.findByAccountId(accountId);
        if (account.isEmpty()) {
            throw new ValidationException("Account not found: " + accountId);
        }
        return account.get();
    }

    public List<Transaction> getTransactionHistory(String accountId) {
        logger.debug("Getting transaction history", Map.of("accountId", accountId));
        return transactionRepository.findByAccountIdOrderedByAppliedAtDesc(accountId);
    }
}
