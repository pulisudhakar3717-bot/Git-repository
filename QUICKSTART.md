# Quick Start Guide

Get the Event Ledger system up and running in under 5 minutes.

## Prerequisites
- Java 17+
- Maven 3.8+
- Docker & Docker Compose (optional, for containerized deployment)
- curl (for testing)

## Option 1: Docker Compose (Easiest)

```bash
# Start both services
docker-compose up --build

# Wait for "UP" status in health checks (~30 seconds)

# In another terminal, test:
curl http://localhost:8080/health
curl http://localhost:8081/health

# Stop services
docker-compose down
```

## Option 2: Local Development

### Terminal 1 - Start Account Service
```bash
cd account-service
mvn spring-boot:run
# Wait for: "Started AccountServiceApplication"
```

### Terminal 2 - Start Event Gateway
```bash
cd event-gateway
mvn spring-boot:run
# Wait for: "Started EventGatewayApplication"
```

### Terminal 3 - Test
```bash
# Submit an event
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

# Get event
curl http://localhost:8080/events/evt-001

# List account events
curl http://localhost:8080/events?account=acct-001

# Check account balance
curl http://localhost:8081/accounts/acct-001/balance

# Health checks
curl http://localhost:8080/health
curl http://localhost:8081/health
```

## Running Tests

```bash
# All tests
mvn test

# Gateway tests only
cd event-gateway && mvn test

# Account Service tests only
cd account-service && mvn test

# Integration tests with build
mvn verify
```

## API Examples

### Submit Event
```bash
curl -X POST http://localhost:8080/events \
  -H "Content-Type: application/json" \
  -d '{
    "eventId": "evt-001",
    "accountId": "acct-001",
    "type": "CREDIT",
    "amount": 150.00,
    "currency": "USD",
    "eventTimestamp": "2026-05-15T14:02:11Z",
    "metadata": {
      "source": "mainframe-batch"
    }
  }'
```

### Get Event
```bash
curl http://localhost:8080/events/evt-001
```

### List Events for Account
```bash
curl http://localhost:8080/events?account=acct-001
```

### Get Account Balance
```bash
curl http://localhost:8081/accounts/acct-001/balance
```

### Get Account Details
```bash
curl http://localhost:8081/accounts/acct-001
```

## Key Features Demonstrated

### 1. Idempotency
```bash
# Submit same event twice - second returns same result
curl -X POST http://localhost:8080/events \
  -H "Content-Type: application/json" \
  -d '{"eventId":"evt-dup","accountId":"acct-001","type":"CREDIT","amount":50.00,"currency":"USD","eventTimestamp":"2026-05-15T15:00:00Z"}'

# Submit again - same response
curl -X POST http://localhost:8080/events \
  -H "Content-Type: application/json" \
  -d '{"eventId":"evt-dup","accountId":"acct-001","type":"CREDIT","amount":50.00,"currency":"USD","eventTimestamp":"2026-05-15T15:00:00Z"}'
```

### 2. Out-of-Order Handling
```bash
# Submit event with later timestamp
curl -X POST http://localhost:8080/events \
  -H "Content-Type: application/json" \
  -d '{"eventId":"evt-100","accountId":"acct-test","type":"CREDIT","amount":100.00,"currency":"USD","eventTimestamp":"2026-05-15T15:00:00Z"}'

# Submit event with earlier timestamp
curl -X POST http://localhost:8080/events \
  -H "Content-Type: application/json" \
  -d '{"eventId":"evt-101","accountId":"acct-test","type":"DEBIT","amount":30.00,"currency":"USD","eventTimestamp":"2026-05-15T14:00:00Z"}'

# List - returned in chronological order
curl http://localhost:8080/events?account=acct-test
# evt-101 appears first (earlier timestamp)
```

### 3. Trace ID Propagation
```bash
# Request includes trace ID
curl -X POST http://localhost:8080/events \
  -H "Content-Type: application/json" \
  -H "X-Trace-ID: custom-trace-123" \
  -d '{"eventId":"evt-trace","accountId":"acct-trace","type":"CREDIT","amount":100.00,"currency":"USD","eventTimestamp":"2026-05-15T10:00:00Z"}'

# Response includes trace ID
# Check logs for: [custom-trace-123] event-gateway - ...
```

### 4. Validation
```bash
# Invalid type
curl -X POST http://localhost:8080/events \
  -H "Content-Type: application/json" \
  -d '{"eventId":"evt-invalid","accountId":"acct-001","type":"TRANSFER","amount":100.00,"currency":"USD","eventTimestamp":"2026-05-15T10:00:00Z"}'
# Returns: 400 Bad Request

# Zero amount
curl -X POST http://localhost:8080/events \
  -H "Content-Type: application/json" \
  -d '{"eventId":"evt-zero","accountId":"acct-001","type":"CREDIT","amount":0,"currency":"USD","eventTimestamp":"2026-05-15T10:00:00Z"}'
# Returns: 400 Bad Request
```

### 5. Circuit Breaker (Graceful Degradation)
```bash
# Stop Account Service while Gateway is running

# POST /events returns 503 Service Unavailable
curl -X POST http://localhost:8080/events \
  -H "Content-Type: application/json" \
  -d '...'
# Returns: 503 Service Unavailable

# But GET endpoints still work (local data only)
curl http://localhost:8080/events/evt-001
# Returns: 200 OK (uses local cache)

# Restart Account Service - circuit breaker auto-recovers in 2 seconds
```

## Troubleshooting

### Port Already in Use
```bash
# Change port in application.yml
# or kill process using port:
# Linux/Mac: lsof -i :8080
# Windows: netstat -ano | findstr :8080
```

### Tests Failing
```bash
# Clear Maven cache
mvn clean

# Ensure services not running
pkill -f "java.*spring-boot-run"

# Run tests again
mvn test
```

### Docker Issues
```bash
# Clean up containers
docker-compose down -v

# Rebuild images
docker-compose up --build

# View logs
docker-compose logs -f event-gateway
docker-compose logs -f account-service
```

## Documentation

- **README.md** - Complete system documentation (15K+)
- **IMPLEMENTATION_SUMMARY.md** - What was built and how
- **CONTRIBUTING.md** - Development guidelines
- **PROJECT_STRUCTURE.md** - File organization

## Next Steps

1. **Run the system** - Use Docker Compose or local terminals
2. **Run the tests** - Verify everything works: `mvn test`
3. **Explore the API** - Try the curl examples above
4. **Read the code** - Understand the implementation
5. **Check the logs** - See distributed tracing in action
6. **Extend the system** - See CONTRIBUTING.md for guidelines

## Support

All code is well-documented with:
- Inline comments for complex logic
- Test cases demonstrating usage
- README with extensive examples
- Contributing guidelines for extensions

Enjoy! 🚀
