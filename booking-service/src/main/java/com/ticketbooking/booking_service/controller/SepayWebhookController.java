package com.ticketbooking.booking_service.controller;

import com.ticketbooking.booking_service.dto.SepayWebhookRequest;
import com.ticketbooking.booking_service.service.SepayPaymentService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import java.util.Map;

@RestController
@RequestMapping("/api/webhooks/sepay")
public class SepayWebhookController {
	private final SepayPaymentService payments;
	public SepayWebhookController(SepayPaymentService payments) { this.payments = payments; }
	@PostMapping
	public ResponseEntity<Map<String, Boolean>> receive(@RequestHeader(value="Authorization", required=false) String authorization,
			@RequestBody SepayWebhookRequest request) {
		payments.authenticate(authorization);
		payments.receive(request);
		return ResponseEntity.status(201).body(Map.of("success", true));
	}
}
