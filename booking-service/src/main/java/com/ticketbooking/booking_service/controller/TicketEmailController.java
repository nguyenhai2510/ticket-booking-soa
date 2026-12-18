package com.ticketbooking.booking_service.controller;

import java.util.UUID;
import com.ticketbooking.booking_service.client.UserServiceClient;
import com.ticketbooking.booking_service.service.TicketEmailService;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/bookings/{bookingId}/ticket-email")
public class TicketEmailController {
    private final UserServiceClient users;
    private final TicketEmailService emails;
    public TicketEmailController(UserServiceClient users, TicketEmailService emails) { this.users = users; this.emails = emails; }

    @PostMapping("/resend")
    @ResponseStatus(HttpStatus.ACCEPTED)
    public void resend(@RequestHeader(value="Authorization", required=false) String authorization, @PathVariable UUID bookingId) {
        if (authorization == null || authorization.isBlank()) throw new ResponseStatusException(HttpStatus.UNAUTHORIZED);
        var user = users.currentUser(authorization);
        if (user == null || user.getId() == null) throw new ResponseStatusException(HttpStatus.UNAUTHORIZED);
        if (!"ADMIN".equals(user.getRole())) throw new ResponseStatusException(HttpStatus.FORBIDDEN);
        emails.requestResend(bookingId, user.getId());
    }
}
