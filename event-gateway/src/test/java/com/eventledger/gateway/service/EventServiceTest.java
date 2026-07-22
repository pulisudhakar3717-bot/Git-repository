package com.eventledger.gateway.service;

import com.eventledger.gateway.client.AccountServiceClient;
import com.eventledger.gateway.dto.EventRequest;
import com.eventledger.gateway.exception.ValidationException;
import com.eventledger.gateway.model.Event;
import com.eventledger.gateway.repository.EventRepository;
import com.fasterxml.jackson.core.JsonProcessingException;
import jakarta.persistence.EntityManager;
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

@DisplayName("EventService Tests")
class EventServiceTest {

    private EventService eventService;

    @Mock
    private EventRepository eventRepository;

    @Mock
    private AccountServiceClient accountServiceClient;

    @Mock
    private EntityManager entityManager;

    @BeforeEach
    void setUp() {
        MockitoAnnotations.openMocks(this);
        eventService = new EventService(eventRepository, accountServiceClient, entityManager);
    }

    @Test
    @DisplayName("Should submit valid event successfully")
    void testSubmitValidEvent() throws JsonProcessingException {
        EventRequest request = new EventRequest();
        request.setEventId("evt-001");
        request.setAccountId("acct-123");
        request.setType("CREDIT");
        request.setAmount(new BigDecimal("150.00"));
        request.setCurrency("USD");
        request.setEventTimestamp(Instant.now());

        Event savedEvent = new Event(
                request.getEventId(),
                request.getAccountId(),
                request.getType(),
                request.getAmount(),
                request.getCurrency(),
                request.getEventTimestamp(),
                null
        );
        savedEvent.setId(1L);
        savedEvent.setStatus("APPLIED");

        when(eventRepository.findByEventId("evt-001")).thenReturn(Optional.empty());
        when(eventRepository.save(any(Event.class))).thenReturn(savedEvent);
        when(accountServiceClient.applyTransaction(anyString(), anyString(), any(BigDecimal.class)))
                .thenReturn(java.util.Map.of("success", true));

        var response = eventService.submitEvent(request, "trace-123");

        assertNotNull(response);
        assertEquals("evt-001", response.getEventId());
        assertEquals("APPLIED", response.getStatus());
        verify(eventRepository).save(any(Event.class));
    }

    @Test
    @DisplayName("Should enforce idempotency for duplicate events")
    void testIdempotency() throws JsonProcessingException {
        String eventId = "evt-001";
        Event existingEvent = new Event(eventId, "acct-123", "CREDIT", 
                new BigDecimal("100.00"), "USD", Instant.now(), null);
        existingEvent.setId(1L);
        existingEvent.setStatus("APPLIED");

        when(eventRepository.findByEventId(eventId)).thenReturn(Optional.of(existingEvent));

        EventRequest request = new EventRequest();
        request.setEventId(eventId);
        request.setAccountId("acct-123");
        request.setType("CREDIT");
        request.setAmount(new BigDecimal("100.00"));
        request.setCurrency("USD");
        request.setEventTimestamp(Instant.now());

        var response = eventService.submitEvent(request, "trace-123");

        assertNotNull(response);
        assertEquals(eventId, response.getEventId());
        verify(eventRepository, times(1)).findByEventId(eventId);
        verify(eventRepository, never()).save(any(Event.class));
    }

    @Test
    @DisplayName("Should reject event with missing eventId")
    void testValidationMissingEventId() throws JsonProcessingException {
        EventRequest request = new EventRequest();
        request.setEventId(null);
        request.setAccountId("acct-123");
        request.setType("CREDIT");
        request.setAmount(new BigDecimal("100.00"));
        request.setCurrency("USD");
        request.setEventTimestamp(Instant.now());

        assertThrows(ValidationException.class, () -> eventService.submitEvent(request, "trace-123"));
    }

    @Test
    @DisplayName("Should reject event with invalid type")
    void testValidationInvalidType() throws JsonProcessingException {
        EventRequest request = new EventRequest();
        request.setEventId("evt-001");
        request.setAccountId("acct-123");
        request.setType("INVALID");
        request.setAmount(new BigDecimal("100.00"));
        request.setCurrency("USD");
        request.setEventTimestamp(Instant.now());

        assertThrows(ValidationException.class, () -> eventService.submitEvent(request, "trace-123"));
    }

    @Test
    @DisplayName("Should reject event with zero amount")
    void testValidationZeroAmount() throws JsonProcessingException {
        EventRequest request = new EventRequest();
        request.setEventId("evt-001");
        request.setAccountId("acct-123");
        request.setType("CREDIT");
        request.setAmount(BigDecimal.ZERO);
        request.setCurrency("USD");
        request.setEventTimestamp(Instant.now());

        assertThrows(ValidationException.class, () -> eventService.submitEvent(request, "trace-123"));
    }

    @Test
    @DisplayName("Should retrieve event by ID")
    void testGetEvent() {
        Event event = new Event("evt-001", "acct-123", "CREDIT", 
                new BigDecimal("100.00"), "USD", Instant.now(), null);
        event.setId(1L);

        when(eventRepository.findByEventId("evt-001")).thenReturn(Optional.of(event));

        var response = eventService.getEvent("evt-001");

        assertNotNull(response);
        assertEquals("evt-001", response.getEventId());
    }

    @Test
    @DisplayName("Should throw exception for non-existent event")
    void testGetEventNotFound() {
        when(eventRepository.findByEventId("evt-nonexistent")).thenReturn(Optional.empty());

        assertThrows(ValidationException.class, () -> eventService.getEvent("evt-nonexistent"));
    }

    @Test
    @DisplayName("Should handle Account Service failure gracefully")
    void testAccountServiceFailure() throws JsonProcessingException {
        EventRequest request = new EventRequest();
        request.setEventId("evt-001");
        request.setAccountId("acct-123");
        request.setType("CREDIT");
        request.setAmount(new BigDecimal("150.00"));
        request.setCurrency("USD");
        request.setEventTimestamp(Instant.now());

        Event savedEvent = new Event(
                request.getEventId(),
                request.getAccountId(),
                request.getType(),
                request.getAmount(),
                request.getCurrency(),
                request.getEventTimestamp(),
                null
        );
        savedEvent.setId(1L);

        when(eventRepository.findByEventId("evt-001")).thenReturn(Optional.empty());
        when(eventRepository.save(any(Event.class))).thenReturn(savedEvent);
        when(accountServiceClient.applyTransaction(anyString(), anyString(), any(BigDecimal.class)))
                .thenThrow(new AccountServiceClient.AccountServiceException("Service unavailable"));

        var response = eventService.submitEvent(request, "trace-123");

        assertNotNull(response);
        assertEquals("FAILED", response.getStatus());
    }
}
