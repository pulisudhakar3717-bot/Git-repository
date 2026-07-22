package com.eventledger.gateway.controller;

import com.eventledger.gateway.dto.EventRequest;
import com.eventledger.gateway.dto.EventResponse;
import com.eventledger.gateway.exception.ValidationException;
import com.eventledger.gateway.service.EventService;
import com.fasterxml.jackson.core.JsonProcessingException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import jakarta.servlet.http.HttpServletRequest;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/events")
public class EventController {
    private static final Logger logger = LoggerFactory.getLogger(EventController.class);
    
    private final EventService eventService;

    public EventController(EventService eventService) {
        this.eventService = eventService;
    }

    @PostMapping
    public ResponseEntity<EventResponse> submitEvent(@RequestBody EventRequest request, HttpServletRequest httpRequest) {
        String traceId = (String) httpRequest.getAttribute("traceId");
        MDC.put("traceId", traceId);
        MDC.put("serviceName", "event-gateway");
        
        try {
            logger.info("Event submission request", Map.of("eventId", request.getEventId(), "accountId", request.getAccountId()));
            EventResponse response = eventService.submitEvent(request, traceId);
            
            if ("FAILED".equals(response.getStatus())) {
                logger.warn("Event submission resulted in failure", 
                        Map.of("eventId", response.getEventId(), "error", response.getErrorMessage()));
                return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE).body(response);
            }
            
            return ResponseEntity.status(HttpStatus.CREATED).body(response);
        } catch (ValidationException e) {
            logger.error("Validation error during event submission", Map.of("error", e.getMessage()));
            return ResponseEntity.status(HttpStatus.BAD_REQUEST).build();
        } catch (JsonProcessingException e) {
            throw new RuntimeException(e);
        } finally {
            MDC.clear();
        }
    }

    @GetMapping("/{eventId}")
    public ResponseEntity<EventResponse> getEvent(@PathVariable String eventId, HttpServletRequest httpRequest) {
        String traceId = (String) httpRequest.getAttribute("traceId");
        MDC.put("traceId", traceId);
        MDC.put("serviceName", "event-gateway");
        
        try {
            logger.info("Event retrieval request", Map.of("eventId", eventId));
            EventResponse response = eventService.getEvent(eventId);
            return ResponseEntity.ok(response);
        } catch (ValidationException e) {
            logger.warn("Event not found", Map.of("eventId", eventId));
            return ResponseEntity.notFound().build();
        } finally {
            MDC.clear();
        }
    }

    @GetMapping
    public ResponseEntity<List<EventResponse>> getEventsByAccount(@RequestParam String account, HttpServletRequest httpRequest) {
        String traceId = (String) httpRequest.getAttribute("traceId");
        MDC.put("traceId", traceId);
        MDC.put("serviceName", "event-gateway");
        
        try {
            logger.info("Account events retrieval request", Map.of("accountId", account));
            List<EventResponse> responses = eventService.getEventsByAccount(account);
            return ResponseEntity.ok(responses);
        } finally {
            MDC.clear();
        }
    }

    @GetMapping("/health")
    public ResponseEntity<Map<String, String>> health() {
        logger.debug("Health check request");
        return ResponseEntity.ok(Map.of("status", "UP", "service", "event-gateway"));
    }
}
