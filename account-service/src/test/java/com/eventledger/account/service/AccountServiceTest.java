package com.eventledger.account.service;

import com.eventledger.account.dto.TransactionRequest;
import com.eventledger.account.exception.ValidationException;
import com.eventledger.account.model.Account;
import com.eventledger.account.model.Transaction;
import com.eventledger.account.repository.AccountRepository;
import com.eventledger.account.repository.TransactionRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.DisplayName;
import org.mockito.Mock;
import org.mockito.MockitoAnnotations;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@DisplayName("AccountService Tests")
class AccountServiceTest {

    private AccountService accountService;

    @Mock
    private AccountRepository accountRepository;

    @Mock
    private TransactionRepository transactionRepository;

    @BeforeEach
    void setUp() {
        MockitoAnnotations.openMocks(this);
        accountService = new AccountService(accountRepository, transactionRepository);
    }

    @Test
    @DisplayName("Should apply CREDIT transaction to account")
    void testApplyCreditTransaction() {
        Account account = new Account("acct-123");
        account.setBalance(new BigDecimal("100.00"));

        TransactionRequest request = new TransactionRequest();
        request.setType("CREDIT");
        request.setAmount(new BigDecimal("50.00"));

        when(accountRepository.findByAccountId("acct-123")).thenReturn(Optional.of(account));
        when(accountRepository.save(any(Account.class))).thenReturn(account);

        accountService.applyTransaction("acct-123", request);

        assertEquals(new BigDecimal("150.00"), account.getBalance());
        verify(accountRepository).save(any(Account.class));
        verify(transactionRepository).save(any(Transaction.class));
    }

    @Test
    @DisplayName("Should apply DEBIT transaction to account")
    void testApplyDebitTransaction() {
        Account account = new Account("acct-123");
        account.setBalance(new BigDecimal("100.00"));

        TransactionRequest request = new TransactionRequest();
        request.setType("DEBIT");
        request.setAmount(new BigDecimal("30.00"));

        when(accountRepository.findByAccountId("acct-123")).thenReturn(Optional.of(account));
        when(accountRepository.save(any(Account.class))).thenReturn(account);

        accountService.applyTransaction("acct-123", request);

        assertEquals(new BigDecimal("70.00"), account.getBalance());
        verify(accountRepository).save(any(Account.class));
        verify(transactionRepository).save(any(Transaction.class));
    }

    @Test
    @DisplayName("Should create new account if not exists")
    void testCreateNewAccountOnTransaction() {
        TransactionRequest request = new TransactionRequest();
        request.setType("CREDIT");
        request.setAmount(new BigDecimal("100.00"));

        Account newAccount = new Account("acct-456");
        newAccount.setBalance(new BigDecimal("100.00"));

        when(accountRepository.findByAccountId("acct-456")).thenReturn(Optional.empty());
        when(accountRepository.save(any(Account.class))).thenReturn(newAccount);

        accountService.applyTransaction("acct-456", request);

        verify(accountRepository).save(any(Account.class));
        verify(transactionRepository).save(any(Transaction.class));
    }

    @Test
    @DisplayName("Should reject transaction with invalid type")
    void testValidationInvalidType() {
        TransactionRequest request = new TransactionRequest();
        request.setType("INVALID");
        request.setAmount(new BigDecimal("100.00"));

        assertThrows(ValidationException.class, () -> accountService.applyTransaction("acct-123", request));
    }

    @Test
    @DisplayName("Should reject transaction with zero amount")
    void testValidationZeroAmount() {
        TransactionRequest request = new TransactionRequest();
        request.setType("CREDIT");
        request.setAmount(BigDecimal.ZERO);

        assertThrows(ValidationException.class, () -> accountService.applyTransaction("acct-123", request));
    }

    @Test
    @DisplayName("Should get account balance")
    void testGetBalance() {
        Account account = new Account("acct-123");
        account.setBalance(new BigDecimal("500.00"));

        when(accountRepository.findByAccountId("acct-123")).thenReturn(Optional.of(account));

        BigDecimal balance = accountService.getBalance("acct-123");

        assertEquals(new BigDecimal("500.00"), balance);
    }

    @Test
    @DisplayName("Should return zero balance for non-existent account")
    void testGetBalanceNonExistent() {
        when(accountRepository.findByAccountId("acct-nonexistent")).thenReturn(Optional.empty());

        BigDecimal balance = accountService.getBalance("acct-nonexistent");

        assertEquals(BigDecimal.ZERO, balance);
    }

    @Test
    @DisplayName("Should get account details")
    void testGetAccount() {
        Account account = new Account("acct-123");
        account.setId(1L);

        when(accountRepository.findByAccountId("acct-123")).thenReturn(Optional.of(account));

        Account result = accountService.getAccount("acct-123");

        assertNotNull(result);
        assertEquals("acct-123", result.getAccountId());
    }

    @Test
    @DisplayName("Should throw exception for non-existent account")
    void testGetAccountNotFound() {
        when(accountRepository.findByAccountId("acct-nonexistent")).thenReturn(Optional.empty());

        assertThrows(ValidationException.class, () -> accountService.getAccount("acct-nonexistent"));
    }
}
