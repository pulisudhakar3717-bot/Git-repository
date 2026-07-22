#!/bin/bash

# Event Ledger Build and Run Script

set -e

echo "================================================"
echo "Event Ledger - Build and Setup"
echo "================================================"

# Check for Java
if ! command -v java &> /dev/null; then
    echo "ERROR: Java 17+ is not installed"
    exit 1
fi

echo "✓ Java installed: $(java -version 2>&1 | head -1)"

# Check for Maven
if ! command -v mvn &> /dev/null; then
    echo "ERROR: Maven is not installed"
    exit 1
fi

echo "✓ Maven installed: $(mvn -version | head -1)"

# Build the project
echo ""
echo "Building Event Ledger..."
mvn clean package

echo ""
echo "================================================"
echo "Build complete! Services are ready."
echo "================================================"

echo ""
echo "To run the services:"
echo ""
echo "Option 1 - Local (Two terminals):"
echo "  Terminal 1: cd account-service && mvn spring-boot:run"
echo "  Terminal 2: cd event-gateway && mvn spring-boot:run"
echo ""
echo "Option 2 - Docker Compose:"
echo "  docker-compose up --build"
echo ""
echo "Services will be available at:"
echo "  Event Gateway: http://localhost:8080"
echo "  Account Service: http://localhost:8081"
echo ""
