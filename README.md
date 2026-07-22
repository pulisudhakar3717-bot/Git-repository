# Event Ledger - Distributed Financial Transaction Event Processing System

## Architecture Overview

The Event Ledger is a two-microservice system designed to process financial transaction events with attention to idempotency, out-of-order tolerance, observability, and resiliency.

```
┌──────────────────────┐
  Client/Browser ──────→ │ Event Gateway API │ (port 8080)
│ (public-facing) │
└──────┬───────────────┘
│ REST (sync)
▼
┌──────────────────────┐
│ Account Service │ (port 8081)
│ (internal) │
└──────────────────────┘
```

### Event Gateway API
- **Role**: Public-facing service that receives transaction events
- **Key Responsibilities**:
  - Event validation and storage
  - Idempotency enforcement (prevents duplicate processing)
  - Trace ID generation and propagation
  - Circuit breaker protection when calling Account Service
  - Graceful degradation when Account Service is unavailable

### Account Service
- **Role**: Internal service managing account state
- **Key Responsibilities**:
  - Account balance tracking
  - Transaction history recording
  - Balance computation (sum of credits - sum of debits)
  - Trace ID propagation for observability

---

## Technology Stack

- **Language**: Java 17
- **Framework**: Spring Boot 3.1.5
- **Database**: H2 (in-memory, embedded per service)
- **ORM**: JPA/Hibernate
- **Tracing**: OpenTelemetry for distributed trace propagation
- **Logging**: JSON-formatted structured logging via Logback + Logstash encoder
- **Resiliency**: Resilience4j Circuit Breaker pattern
- **Testing**: JUnit 5, Mockito, Spring Boot Test
- **Build**: Maven 3.8.1
- **Containerization**: Docker & Docker Compose

---

## Key Features

### 1. Idempotency
- Same event ID submitted multiple times will not create duplicates
- Uses database unique constraint on `event_id`
- Returns original event on duplicate submission

### 2. Out-of-Order Event Tolerance
- Events may arrive with earlier timestamps than previously received events
- Gateway stores all events regardless of arrival order
- Event listings are always returned in chronological order by `eventTimestamp`
- Balances are always correct regardless of event arrival order (transactions use timestamps)

### 3. Distributed Tracing
- **X-Trace-ID** header generated at Gateway for each request
- Propagated to Account Service via HTTP headers
- Both services log trace ID in structured logs
- MDC (Mapped Diagnostic Context) integration for thread-safe trace context

### 4. Observability
- **Structured JSON logging**: Service name, trace ID, timestamp, log level
- **Health checks**: `/health` endpoint on both services
- **Custom metrics**: Request counts, error rates (logged)
- **Example log output**:
  ```json
  {
    "timestamp": "2026-05-15T14:02:11.123Z",
    "level": "INFO",
    "serviceName": "event-gateway",
    "traceId": "550e8400-e29b-41d4-a716-446655440000",
    "message": "Event submitted successfully",
    "eventId": "evt-001"
  }
  ```

### 5. Resiliency Pattern: Circuit Breaker
- **Pattern**: Resilience4j Circuit Breaker on Gateway → Account Service calls
- **Configuration**:
  - Sliding window size: 10 requests
  - Failure rate threshold: 50%
  - Minimum calls before evaluating: 5
  - Wait duration in open state: 2 seconds
  - Permits 3 calls in half-open state
- **Behavior**:
  - **CLOSED**: Normal operation, calls pass through
  - **OPEN**: After failure threshold reached, fast-fails with error
  - **HALF_OPEN**: After wait duration, allows trial calls
- **Fallback**: Returns `503 Service Unavailable` to client

### 6. Graceful Degradation
- **POST /events**: Returns `503 Service Unavailable` when Account Service is down
- **GET /events/{id}**: Still works (local data only)
- **GET /events?account=**: Still works (local data only)
- **GET /accounts/*/balance**: Returns error indicating Account Service unreachable

---

## Setup Instructions

### Prerequisites
- Java 17+
- Maven 3.8+
- Docker & Docker Compose (for containerized deployment)

### Local Setup (Without Docker)

#### 1. Clone the Repository
```bash
git clone <repository-url>
cd event-ledger
```

#### 2. Build Both Services
```bash
mvn clean package
```

#### 3. Start Account Service
```bash
cd account-service
mvn spring-boot:run
```
Service will be available at `http://localhost:8081`

#### 4. In another terminal, Start Event Gateway
```bash
cd event-gateway
mvn spring-boot:run -Daccount-service.url=http://localhost:8081
```
Service will be available at `http://localhost:8080`

#### 5. Run Tests
```bash
mvn test
```

### Docker Compose Setup (Recommended)

#### 1. Build and Start Both Services
```bash
docker-compose up --build
```

#### 2. Verify Services Are Running
```bash
# Event Gateway health check
curl http://localhost:8080/health

# Account Service health check
curl http://localhost:8081/health
```

#### 3. Stop Services
```bash
docker-compose down
```

---

## API Endpoints

### Event Gateway API (Port 8080)

#### Submit Event
```bash
POST /events
Content-Type: application/json

{
  "eventId": "evt-001",
  "accountId": "acct-123",
  "type": "CREDIT",
  "amount": 150.00,
  "currency": "USD",
  "eventTimestamp": "2026-05-15T14:02:11Z",
  "metadata": {
    "source": "mainframe-batch",
    "batchId": "B-9042"
  }
}
```

#### Get Event by ID
```bash
GET /events/{eventId}
```

#### List Account Events (Chronological Order)
```bash
GET /events?account={accountId}
```

#### Health Check
```bash
GET /health
```

### Account Service API (Port 8081)

#### Apply Transaction
```bash
POST /accounts/{accountId}/transactions
Content-Type: application/json
X-Trace-ID: <trace-id>

{
  "type": "CREDIT",
  "amount": 150.00
}
```

#### Get Account Balance
```bash
GET /accounts/{accountId}/balance
X-Trace-ID: <trace-id>
```

#### Get Account Details
```bash
GET /accounts/{accountId}
X-Trace-ID: <trace-id>
```

#### Health Check
```bash
GET /health
```

---

## Example Workflow

### 1. Submit Transaction Event
```bash
curl -X POST http://localhost:8080/events \
  -H "Content-Type: application/json" \
  -d '{
    "eventId": "evt-001",
    "accountId": "acct-001",
    "type": "CREDIT",
    "amount": 100.00,
    "currency": "USD",
    "eventTimestamp": "2026-05-15T10:00:00Z"
  }'
```

Response (201 Created):
```json
{
  "eventId": "evt-001",
  "accountId": "acct-001",
  "type": "CREDIT",
  "amount": 100.00,
  "currency": "USD",
  "eventTimestamp": "2026-05-15T10:00:00Z",
  "status": "APPLIED",
  "receivedAt": "2026-05-15T14:02:11.123Z"
}
```

### 2. Duplicate Submission (Idempotency Check)
```bash
curl -X POST http://localhost:8080/events \
  -H "Content-Type: application/json" \
  -d '{ same event as above }'
```

Response (201 Created) - same as original, no duplicate created

### 3. List Events for Account
```bash
curl http://localhost:8080/events?account=acct-001
```

Response (200 OK):
```json
[
  {
    "eventId": "evt-001",
    "accountId": "acct-001",
    "type": "CREDIT",
    "amount": 100.00,
    "currency": "USD",
    "eventTimestamp": "2026-05-15T10:00:00Z",
    "status": "APPLIED",
    "receivedAt": "2026-05-15T14:02:11.123Z"
  }
]
```

### 4. Submit Out-of-Order Event
```bash
curl -X POST http://localhost:8080/events \
  -H "Content-Type: application/json" \
  -d '{
    "eventId": "evt-002",
    "accountId": "acct-001",
    "type": "DEBIT",
    "amount": 30.00,
    "currency": "USD",
    "eventTimestamp": "2026-05-15T09:00:00Z"
  }'
```

Events will be returned in chronological order despite being submitted out of order.

---

## Running Tests

### Run All Tests
```bash
mvn test
```

### Run Tests for Specific Module
```bash
cd event-gateway
mvn test

cd account-service
mvn test
```

### Test Coverage

#### Event Gateway Tests
- ✅ Valid event submission and retrieval
- ✅ Idempotency enforcement
- ✅ Validation of all required fields
- ✅ Rejection of invalid types, zero amounts
- ✅ Out-of-order event handling
- ✅ Account event listing in chronological order
- ✅ Account Service failure handling
- ✅ Circuit breaker behavior
- ✅ Trace ID propagation
- ✅ Health check endpoint

#### Account Service Tests
- ✅ Credit transaction application
- ✅ Debit transaction application
- ✅ Multiple sequential transactions
- ✅ Automatic account creation on first transaction
- ✅ Correct balance computation
- ✅ Transaction validation
- ✅ Account retrieval and history
- ✅ Health check endpoint

---

## Resiliency Pattern Explanation: Circuit Breaker

### Why Circuit Breaker?

The Circuit Breaker pattern was chosen because:

1. **Fail Fast**: Prevents cascading failures by stopping calls to a failing service
2. **Resource Protection**: Prevents thread pool exhaustion on repeated failures
3. **Recovery**: Automatically attempts recovery via half-open state
4. **Observable**: Clear error messages to clients

### How It Works

The Gateway implements a circuit breaker on calls to the Account Service:

1. **CLOSED State** (Normal):
   - Requests pass through normally
   - Failures are counted
   - If failure rate exceeds 50% over 10 requests, circuit opens

2. **OPEN State** (Service Down):
   - All calls fail fast with `AccountServiceException`
   - Client receives `503 Service Unavailable`
   - Waits 2 seconds before attempting recovery

3. **HALF_OPEN State** (Testing Recovery):
   - Limited calls (3) allowed through to test if service recovered
   - If successful, circuit closes
   - If still failing, circuit opens again

### Event Flow with Circuit Breaker

- **Service Healthy**: POST /events → Gateway → Account Service → 201 Created
- **Service Failing**: POST /events → Circuit Breaker Open → 503 Service Unavailable
- **GET /events**: Still works (local data, no Account Service call)

### Configuration

```yaml
resilience4j:
  circuitbreaker:
    instances:
      accountService:
        registerHealthIndicator: true
        slidingWindowSize: 10
        minimumNumberOfCalls: 5
        permittedNumberOfCallsInHalfOpenState: 3
        automaticTransitionFromOpenToHalfOpenEnabled: true
        waitDurationInOpenState: 2s
        failureRateThreshold: 50
```

---

## Trace Propagation Flow

### Example: Full Request Flow with Tracing

1. **Client Request**:
   ```
   POST /events
   X-Trace-ID: 550e8400-e29b-41d4-a716-446655440000
   ```

2. **Event Gateway**:
   - Receives request
   - Extracts trace ID from header (or generates new one)
   - Stores in MDC: `MDC.put("traceId", "550e8400-...")`
   - Logs: `"Submitting event"` with traceId
   - Calls Account Service

3. **Gateway → Account Service Call**:
   ```
   POST /accounts/acct-123/transactions
   X-Trace-ID: 550e8400-e29b-41d4-a716-446655440000
   Content-Type: application/json
   ```

4. **Account Service**:
   - Receives request
   - Extracts trace ID from header
   - Stores in MDC
   - Logs: `"Transaction request received"` with traceId
   - Processes transaction
   - Returns response with same trace ID

5. **Response Headers**:
   ```
   X-Trace-ID: 550e8400-e29b-41d4-a716-446655440000
   ```

6. **Full Trace Log**:
   ```
   [550e8400...] event-gateway - Submitting event evt-001
   [550e8400...] event-gateway - Calling Account Service for transaction
   [550e8400...] account-service - Transaction request received
   [550e8400...] account-service - Applying transaction
   [550e8400...] account-service - Transaction applied successfully
   [550e8400...] event-gateway - Event applied successfully
   ```

---

## Database Schema

### Event Gateway Database

**Events Table**:
| Column | Type | Notes |
|--------|------|-------|
| id | BIGINT PRIMARY KEY | Auto-generated |
| event_id | VARCHAR UNIQUE | Unique event identifier |
| account_id | VARCHAR | Target account |
| type | VARCHAR | CREDIT or DEBIT |
| amount | DECIMAL(19,2) | Transaction amount |
| currency | VARCHAR | Currency code |
| event_timestamp | TIMESTAMP | When event occurred |
| metadata | TEXT | JSON metadata |
| received_at | TIMESTAMP | When Gateway received it |
| status | VARCHAR | RECEIVED, APPLIED, or FAILED |
| error_message | TEXT | Error details if FAILED |

### Account Service Database

**Accounts Table**:
| Column | Type | Notes |
|--------|------|-------|
| id | BIGINT PRIMARY KEY | Auto-generated |
| account_id | VARCHAR UNIQUE | Account identifier |
| balance | DECIMAL(19,2) | Current balance |
| created_at | TIMESTAMP | Account creation time |
| updated_at | TIMESTAMP | Last update time |

**Transactions Table**:
| Column | Type | Notes |
|--------|------|-------|
| id | BIGINT PRIMARY KEY | Auto-generated |
| account_id | VARCHAR | Account identifier |
| type | VARCHAR | CREDIT or DEBIT |
| amount | DECIMAL(19,2) | Transaction amount |
| balance_after | DECIMAL(19,2) | Balance after transaction |
| applied_at | TIMESTAMP | When transaction was applied |

---

## Troubleshooting

### Services Won't Start
1. Check if ports 8080 and 8081 are available
2. Ensure Java 17+ is installed: `java -version`
3. Check Maven is installed: `mvn -version`

### Tests Fail
1. Ensure both services are not running
2. Clear Maven cache: `mvn clean`
3. Run tests: `mvn test`

### Account Service Connection Refused
1. Ensure Account Service is running on port 8081
2. Check logs for errors
3. Verify firewall allows localhost connections

### Circuit Breaker Always Open
1. Verify Account Service is healthy: `curl http://localhost:8081/health`
2. Check logs for specific errors
3. Circuit breaker automatically closes after 2 seconds of recovery

---

## Development Notes

### Adding New Features

1. **Add Event Gateway Endpoint**:
   - Create controller method
   - Add service layer logic
   - Add tests
   - Update this README

2. **Add Account Service Endpoint**:
   - Create controller method
   - Add service layer logic
   - Add tests
   - Update this README

3. **Modify Event Validation**:
   - Update `EventService.validateEventRequest()`
   - Add test cases
   - Update this README

### Logging Best Practices

Always log with trace ID and service context:
```java
logger.info("Operation succeeded", 
    Map.of("traceId", MDC.get("traceId"), 
           "accountId", accountId,
           "amount", amount));
```

### Testing Best Practices

1. Unit test business logic
2. Integration test API endpoints
3. Mock external dependencies (Account Service)
4. Test error paths and validation

---

## Future Enhancements (Bonus Opportunities)

- [ ] OpenTelemetry Collector + Jaeger for trace visualization
- [ ] Prometheus metrics endpoint for monitoring
- [ ] Retry with exponential backoff + jitter
- [ ] Rate limiting on the Gateway
- [ ] Contract tests (Pact) between services
- [ ] Async fallback with event queue when Account Service is down
- [ ] Audit logging for compliance
- [ ] Event replay capability
- [ ] Bulk event submission endpoint
- [ ] Advanced filtering on event queries

---

## License

This project is provided as-is for assessment purposes.

---

## Support

For issues or questions, please refer to the code comments and test cases for clarification.
