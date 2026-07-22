# Project Structure

```
event-ledger/
├── README.md                          # Complete documentation
├── pom.xml                            # Parent Maven POM
├── docker-compose.yml                 # Docker Compose configuration
├── build.sh                           # Build script for Linux/Mac
├── build.bat                          # Build script for Windows
├── .gitignore                         # Git ignore rules
│
├── event-gateway/                     # Public-facing API service (Port 8080)
│   ├── pom.xml                        # Event Gateway dependencies
│   ├── Dockerfile                     # Docker image definition
│   ├── src/main/
│   │   ├── java/com/eventledger/gateway/
│   │   │   ├── EventGatewayApplication.java    # Spring Boot main class
│   │   │   ├── controller/
│   │   │   │   └── EventController.java        # REST endpoints
│   │   │   ├── service/
│   │   │   │   └── EventService.java           # Business logic
│   │   │   ├── repository/
│   │   │   │   └── EventRepository.java        # JPA repository
│   │   │   ├── model/
│   │   │   │   └── Event.java                  # Event entity
│   │   │   ├── dto/
│   │   │   │   ├── EventRequest.java           # Incoming request DTO
│   │   │   │   └── EventResponse.java          # Response DTO
│   │   │   ├── client/
│   │   │   │   └── AccountServiceClient.java   # HTTP client with Circuit Breaker
│   │   │   ├── config/
│   │   │   │   └── TracingConfig.java          # Tracing and MDC setup
│   │   │   └── exception/
│   │   │       └── ValidationException.java    # Custom exception
│   │   └── resources/
│   │       └── application.yml                 # Configuration
│   └── src/test/
│       └── java/com/eventledger/gateway/
│           ├── service/
│           │   └── EventServiceTest.java       # Unit tests
│           └── integration/
│               └── EventGatewayIntegrationTest.java  # Integration tests
│
├── account-service/                   # Internal Account Service (Port 8081)
│   ├── pom.xml                        # Account Service dependencies
│   ├── Dockerfile                     # Docker image definition
│   ├── src/main/
│   │   ├── java/com/eventledger/account/
│   │   │   ├── AccountServiceApplication.java  # Spring Boot main class
│   │   │   ├── controller/
│   │   │   │   └── AccountController.java      # REST endpoints
│   │   │   ├── service/
│   │   │   │   └── AccountService.java         # Business logic
│   │   │   ├── repository/
│   │   │   │   ├── AccountRepository.java      # JPA repository
│   │   │   │   └── TransactionRepository.java  # Transaction repository
│   │   │   ├── model/
│   │   │   │   ├── Account.java                # Account entity
│   │   │   │   └── Transaction.java            # Transaction entity
│   │   │   ├── dto/
│   │   │   │   └── TransactionRequest.java     # Request DTO
│   │   │   ├── config/
│   │   │   │   └── TracingConfig.java          # Tracing setup
│   │   │   └── exception/
│   │   │       └── ValidationException.java    # Custom exception
│   │   └── resources/
│   │       └── application.yml                 # Configuration
│   └── src/test/
│       └── java/com/eventledger/account/
│           ├── service/
│           │   └── AccountServiceTest.java     # Unit tests
│           └── integration/
│               └── AccountServiceIntegrationTest.java  # Integration tests
│
└── docs/                              # (Optional) Additional documentation
    ├── ARCHITECTURE.md                # Detailed architecture notes
    ├── TESTING.md                     # Testing strategy
    └── DEPLOYMENT.md                  # Deployment guide
```

## Key Components

### Event Gateway Service
- **Responsibility**: Receives and validates events, enforces idempotency, manages event storage
- **Ports**: 8080 (public)
- **Database**: H2 (in-memory) - Event storage
- **Key Classes**:
  - `EventGatewayApplication`: Entry point
  - `EventController`: REST API endpoints
  - `EventService`: Business logic
  - `AccountServiceClient`: HTTP client with Circuit Breaker
  - `Event`: JPA entity for event storage

### Account Service
- **Responsibility**: Manages account balances, processes transactions
- **Ports**: 8081 (internal)
- **Database**: H2 (in-memory) - Account and transaction storage
- **Key Classes**:
  - `AccountServiceApplication`: Entry point
  - `AccountController`: REST API endpoints
  - `AccountService`: Business logic
  - `Account`, `Transaction`: JPA entities

## Technology Stack

- **Java 17**: Language and runtime
- **Spring Boot 3.1.5**: Application framework
- **Spring Data JPA**: ORM
- **H2**: In-memory database
- **OpenTelemetry**: Distributed tracing
- **Resilience4j**: Circuit breaker pattern
- **JUnit 5**: Testing framework
- **Mockito**: Mocking framework
- **Maven**: Build tool
- **Docker**: Containerization

## Build & Deployment

- `pom.xml`: Parent Maven POM with dependency management
- `event-gateway/pom.xml`: Event Gateway dependencies
- `account-service/pom.xml`: Account Service dependencies
- `Dockerfile`: Individual service containerization
- `docker-compose.yml`: Multi-service orchestration
- `build.sh`, `build.bat`: Build automation scripts

## Testing

- **Unit Tests**: Service layer tests with mocks
- **Integration Tests**: Controller and API tests with embedded servers
- **Test Coverage**:
  - Event validation
  - Idempotency
  - Out-of-order handling
  - Balance computation
  - Circuit breaker behavior
  - Trace propagation
