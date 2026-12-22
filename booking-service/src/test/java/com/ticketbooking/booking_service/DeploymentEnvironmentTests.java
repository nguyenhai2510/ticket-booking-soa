package com.ticketbooking.booking_service;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.core.env.MutablePropertySources;
import org.springframework.core.env.PropertySourcesPropertyResolver;
import org.springframework.core.env.SystemEnvironmentPropertySource;

class DeploymentEnvironmentTests {

    @Test
    void composeVariablesResolveForMailAndWebAddress() {
        var sources = new MutablePropertySources();
        sources.addFirst(new SystemEnvironmentPropertySource("test", Map.of(
                "EVENTPASS_WEB_URL", "https://tickets.example.org",
                "EVENTPASS_TICKET_MAIL_ENABLED", "true",
                "EVENTPASS_MAIL_FROM", "noreply@example.org")));
        var resolver = new PropertySourcesPropertyResolver(sources);
        assertEquals("https://tickets.example.org", resolver.getProperty("eventpass.web-url"));
        assertEquals("true", resolver.getProperty("eventpass.ticket-mail.enabled"));
        assertEquals("noreply@example.org", resolver.getProperty("eventpass.mail.from"));
    }
}
