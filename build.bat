@echo off
REM Event Ledger Build and Run Script for Windows

setlocal enabledelayedexpansion

echo.
echo ================================================
echo Event Ledger - Build and Setup
echo ================================================
echo.

REM Check for Java
java -version >nul 2>&1
if %errorlevel% neq 0 (
    echo ERROR: Java 17+ is not installed
    exit /b 1
)

for /f "tokens=3" %%A in ('java -version 2^>^&1 ^| findstr /R "version"') do (
    echo ✓ Java installed: %%A
)

REM Check for Maven
mvn -version >nul 2>&1
if %errorlevel% neq 0 (
    echo ERROR: Maven is not installed
    exit /b 1
)

for /f "tokens=3" %%A in ('mvn -version 2^>^&1 ^| findstr /R "Apache Maven"') do (
    echo ✓ Maven installed: %%A
)

echo.
echo Building Event Ledger...
echo.

cd /d %~dp0
mvn clean package

if %errorlevel% neq 0 (
    echo.
    echo ERROR: Build failed
    exit /b 1
)

echo.
echo ================================================
echo Build complete! Services are ready.
echo ================================================
echo.
echo To run the services:
echo.
echo Option 1 - Local (Two terminals):
echo   Terminal 1: cd account-service ^&^& mvn spring-boot:run
echo   Terminal 2: cd event-gateway ^&^& mvn spring-boot:run
echo.
echo Option 2 - Docker Compose:
echo   docker-compose up --build
echo.
echo Services will be available at:
echo   Event Gateway: http://localhost:8080
echo   Account Service: http://localhost:8081
echo.

endlocal
