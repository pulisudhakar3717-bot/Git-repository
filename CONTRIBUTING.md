# Contributing Guidelines

This document provides guidance for developing and extending the Event Ledger system.

## Development Workflow

### 1. Setting Up Development Environment

1. Clone the repository
2. Install Java 17+ and Maven 3.8+
3. Build the project: `mvn clean package`
4. Run tests: `mvn test`

### 2. Running Services Locally

**Terminal 1 - Account Service**:
```bash
cd account-service
mvn spring-boot:run
```

**Terminal 2 - Event Gateway**:
```bash
cd event-gateway
mvn spring-boot:run -Daccount-service.url=http://localhost:8081
```

### 3. Testing Changes

Always run tests before committing:
```bash
mvn test
mvn verify  # includes integration tests
```

## Code Organization

### Event Gateway Changes

**Adding a New API Endpoint**:
1. Add method to `EventController`
2. Implement logic in `EventService`
3. Add unit tests in `EventServiceTest`
4. Add integration tests in `EventGatewayIntegrationTest`
5. Update README with endpoint documentation

**Example**:
```java
// Controller
@GetMapping("/events/search")
public ResponseEntity<List<EventResponse>> search(@RequestParam String query) {
    return ResponseEntity.ok(eventService.search(query));
}

// Service
public List<EventResponse> search(String query) {
    logger.debug("Searching events", Map.of("query", query));
    return eventRepository.findByQuery(query).stream()
            .map(this::toResponse).toList();
}
```

### Account Service Changes

**Adding New Account Features**:
1. Extend `AccountService` with new methods
2. Add controller endpoints in `AccountController`
3. Add unit tests in `AccountServiceTest`
4. Add integration tests in `AccountServiceIntegrationTest`

## Logging Standards

Always include trace ID in logs:

```java
// Use Map-based logging for structured output
logger.info("Event submitted successfully",
    Map.of(
        "traceId", MDC.get("traceId"),
        "eventId", event.getEventId(),
        "accountId", event.getAccountId(),
        "amount", event.getAmount()
    )
);

// For errors
logger.error("Failed to apply transaction",
    Map.of(
        "traceId", MDC.get("traceId"),
        "accountId", accountId,
        "error", exception.getMessage()
    ),
    exception
);
```

## Testing Standards

### Unit Tests
- Test service layer in isolation
- Mock external dependencies
- Use descriptive test names with `@DisplayName`

```java
@Test
@DisplayName("Should apply CREDIT transaction to account")
void testApplyCreditTransaction() {
    // Arrange
    Account account = new Account("acct-123");
    
    // Act
    accountService.applyTransaction("acct-123", request);
    
    // Assert
    assertEquals(expected, actual);
}
```

### Integration Tests
- Test full API endpoints
- Use `@SpringBootTest` for full context
- Use `MockMvc` for HTTP testing

```java
@SpringBootTest
@AutoConfigureMockMvc
class EventGatewayIntegrationTest {
    @Test
    void testSubmitEvent() throws Exception {
        mockMvc.perform(post("/events")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated());
    }
}
```

## Database Schema Changes

If adding new entities or fields:

1. Create new entity with JPA annotations
2. Define repository interface
3. Ensure `ddl-auto: create-drop` handles migration
4. Document schema in README

## Error Handling

Use descriptive error messages:

```java
// Bad
throw new ValidationException("Invalid input");

// Good
throw new ValidationException("amount must be greater than 0, received: " + amount);
```

## Git Commit Guidelines

Write clear, descriptive commit messages:

```
Add circuit breaker monitoring endpoint

- Add /metrics endpoint to Gateway
- Expose circuit breaker state and metrics
- Add tests for metrics endpoint
- Update README with metrics documentation

Fixes #123
```

## Performance Considerations

1. **Database Queries**: Use appropriate indexes for frequently queried fields
   - `eventId`, `accountId` are already indexed via unique constraints
   - Consider adding index on `eventTimestamp` for range queries

2. **Connection Pooling**: Configure appropriate pool sizes
   ```yaml
   spring.datasource.hikari.maximum-pool-size: 20
   ```

3. **Logging Levels**: Use appropriate levels
   - DEBUG: Detailed diagnostic information
   - INFO: General informational messages
   - WARN: Warning conditions
   - ERROR: Error conditions

## Security Considerations

1. **Input Validation**: Always validate inputs from clients
2. **SQL Injection**: Use parameterized queries (JPA handles this)
3. **Trace ID**: Never log sensitive data in trace context
4. **Circuit Breaker**: Implement timeouts on external calls

## Documentation

Keep documentation in sync with code:
- Update README for API changes
- Update PROJECT_STRUCTURE.md for new modules
- Add inline comments for complex logic
- Document configuration options in application.yml

## Code Style

- Follow Java conventions (camelCase for variables, PascalCase for classes)
- Use meaningful variable names
- Limit line length to 120 characters
- Use 4-space indentation

Example:
```java
// Good
public void applyTransaction(String accountId, TransactionRequest request) {
    Account account = accountRepository.findByAccountId(accountId)
            .orElseGet(() -> createNewAccount(accountId));
    // ...
}

// Bad
public void applyTx(String acctId, TxReq req) {
    Account a = accountRepository.findByAccountId(acctId)
            .orElseGet(() -> new Account(acctId));
    // ...
}
```

## Extending Resiliency

### Adding Timeout + Retry

```java
@CircuitBreaker(name = "accountService")
@Retry(name = "accountService")
@Timeout(name = "accountService")
public void callAccountService() {
    // ...
}
```

Configure in `application.yml`:
```yaml
resilience4j:
  retry:
    instances:
      accountService:
        maxAttempts: 3
        waitDuration: 100ms
        retryExceptions:
          - java.net.ConnectException
  timeout:
    instances:
      accountService:
        timeoutDuration: 5s
```

## Monitoring & Observability

### Adding Custom Metrics

```java
@Component
public class EventMetrics {
    private final MeterRegistry meterRegistry;
    
    public EventMetrics(MeterRegistry meterRegistry) {
        this.meterRegistry = meterRegistry;
    }
    
    public void recordEventSubmission(String type) {
        meterRegistry.counter("events.submitted", "type", type).increment();
    }
}
```

### Adding Trace Instrumentation

Use OpenTelemetry annotations:
```java
import io.opentelemetry.instrumentation.annotations.WithSpan;

@WithSpan
public EventResponse submitEvent(EventRequest request) {
    // ...
}
```

## Release Checklist

Before deploying to production:
- [ ] All tests passing (`mvn test`)
- [ ] Code review completed
- [ ] Documentation updated
- [ ] Commit history is clean
- [ ] Docker images built and tested
- [ ] README updated with any configuration changes
- [ ] Version bumped in pom.xml
- [ ] CHANGELOG.md updated

## Questions?

Refer to the comprehensive README.md for detailed system documentation.
