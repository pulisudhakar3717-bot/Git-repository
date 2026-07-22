package com.eventledger.gateway.service;

import com.eventledger.gateway.client.AccountServiceClient;
import com.eventledger.gateway.dto.EventRequest;
import com.eventledger.gateway.dto.EventResponse;
import com.eventledger.gateway.exception.ValidationException;
import com.eventledger.gateway.model.Event;
import com.eventledger.gateway.repository.EventRepository;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.stereotype.Service;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceException;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.Optional;

@Service
public class EventService {
    private static final Logger logger = LoggerFactory.getLogger(EventService.class);
    
    private final EventRepository eventRepository;
    private final AccountServiceClient accountServiceClient;
    private final ObjectMapper objectMapper;
    private final EntityManager entityManager;

    public EventService(EventRepository eventRepository, AccountServiceClient accountServiceClient, 
                       EntityManager entityManager) {
        this.eventRepository = eventRepository;
        this.accountServiceClient = accountServiceClient;
        this.objectMapper = new ObjectMapper();
        this.entityManager = entityManager;
    }

    public EventResponse submitEvent(EventRequest request, String traceId) throws JsonProcessingException {
        logger.info("Submitting event", Map.of("traceId", traceId, "eventId", request.getEventId()));

        // Validation
        validateEventRequest(request);

        // Check for idempotency
        Optional<Event> existingEvent = eventRepository.findByEventId(request.getEventId());
        if (existingEvent.isPresent()) {
            logger.info("Event already exists (idempotency check)", 
                    Map.of("traceId", traceId, "eventId", request.getEventId()));
            Event event = existingEvent.get();
            return toResponse(event);
        }

        // Create and store event
        Event event = new Event(
                request.getEventId(),
                request.getAccountId(),
                request.getType(),
                request.getAmount(),
                request.getCurrency(),
                request.getEventTimestamp(),
                request.getMetadata() != null ? objectMapper.writeValueAsString(request.getMetadata()) : null
        );

        try {
            event = eventRepository.save(event);
            logger.info("Event stored", Map.of("traceId", traceId, "eventId", request.getEventId()));
        } catch (PersistenceException e) {
            logger.warn("Event store failed, checking for duplicate", 
                    Map.of("traceId", traceId, "eventId", request.getEventId(), "error", e.getMessage()));
            Optional<Event> retryEvent = eventRepository.findByEventId(request.getEventId());
            if (retryEvent.isPresent()) {
                return toResponse(retryEvent.get());
            }
            throw e;
        }

        // Apply transaction to Account Service
        try {
            accountServiceClient.applyTransaction(
                    request.getAccountId(),
                    request.getType(),
                    request.getAmount()
            );
            event.setStatus("APPLIED");
            logger.info("Event applied successfully", Map.of("traceId", traceId, "eventId", request.getEventId()));
        } catch (AccountServiceClient.AccountServiceException e) {
            event.setStatus("FAILED");
            event.setErrorMessage(e.getMessage());
            logger.error("Event application failed", 
                    Map.of("traceId", traceId, "eventId", request.getEventId(), "error", e.getMessage()));
        }

        event = eventRepository.save(event);
        return toResponse(event);
    }

    public EventResponse getEvent(String eventId) {
        logger.debug("Fetching event", Map.of("eventId", eventId));
        Optional<Event> event = eventRepository.findByEventId(eventId);
        if (event.isEmpty()) {
            throw new ValidationException("Event not found: " + eventId);
        }
        return toResponse(event.get());
    }

    public List<EventResponse> getEventsByAccount(String accountId) {
        logger.debug("Fetching events for account", Map.of("accountId", accountId));
        List<Event> events = eventRepository.findByAccountIdOrderedByTimestamp(accountId);
        return events.stream().map(this::toResponse).toList();
    }

    private void validateEventRequest(EventRequest request) {
        if (request.getEventId() == null || request.getEventId().isBlank()) {
            throw new ValidationException("eventId is required");
        }
        if (request.getAccountId() == null || request.getAccountId().isBlank()) {
            throw new ValidationException("accountId is required");
        }
        if (request.getType() == null || request.getType().isBlank()) {
            throw new ValidationException("type is required");
        }
        if (!request.getType().matches("CREDIT|DEBIT")) {
            throw new ValidationException("type must be CREDIT or DEBIT");
        }
        if (request.getAmount() == null || request.getAmount().signum() <= 0) {
            throw new ValidationException("amount must be greater than 0");
        }
        if (request.getCurrency() == null || request.getCurrency().isBlank()) {
            throw new ValidationException("currency is required");
        }
        if (request.getEventTimestamp() == null) {
            throw new ValidationException("eventTimestamp is required");
        }
    }

    private EventResponse toResponse(Event event) {
        return new EventResponse(
                event.getEventId(),
                event.getAccountId(),
                event.getType(),
                event.getAmount(),
                event.getCurrency(),
                event.getEventTimestamp(),
                event.getStatus(),
                event.getReceivedAt()
        );
    }
}
