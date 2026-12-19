package com.ticketbooking.booking_service;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;
import com.sun.net.httpserver.HttpServer;
import com.ticketbooking.booking_service.client.UserServiceClient;
import com.ticketbooking.booking_service.client.dto.UserDto;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

@SpringBootTest(properties={"eureka.client.enabled=false","eventpass.event-change.interval-ms=3600000"})
class AdminReportHttpIntegrationTests {
    static HttpServer server;
    static AtomicReference<String> authorization = new AtomicReference<>();
    static UUID event=UUID.randomUUID(), category=UUID.randomUUID();
    @DynamicPropertySource static void configure(DynamicPropertyRegistry registry) throws Exception {
        server=HttpServer.create(new InetSocketAddress("127.0.0.1",0),0);
        server.createContext("/api/events/admin", request -> {
            authorization.set(request.getRequestHeaders().getFirst("Authorization"));
            String json="[{\"id\":\""+event+"\",\"title\":\"HTTP Event\",\"dataset\":\"REAL\",\"lifecycleStatus\":\"ON_SALE\",\"ticketCategories\":[{\"id\":\""+category+"\",\"name\":\"Standard\",\"totalQuantity\":20,\"availableQuantity\":15}]}]";
            byte[] bytes=json.getBytes(StandardCharsets.UTF_8);
            request.getResponseHeaders().add("Content-Type","application/json"); request.sendResponseHeaders(200,bytes.length);
            try (var output=request.getResponseBody()) { output.write(bytes); }
        });
        server.start();
        registry.add("spring.cloud.openfeign.client.config.event-service.url",()->"http://127.0.0.1:"+server.getAddress().getPort());
    }
    @AfterAll static void stop() { if(server!=null) server.stop(0); }
    @Autowired WebApplicationContext context;
    @MockitoBean UserServiceClient users;
    @MockitoBean org.springframework.mail.javamail.JavaMailSender sender;
    @Test void forwardsAdminTokenAndDeserializesEventInventoryThroughFeign() throws Exception {
        var admin=new UserDto(); admin.setId(UUID.randomUUID()); admin.setRole("ADMIN");
        when(users.currentUser("Bearer admin")).thenReturn(admin);
        var mvc=MockMvcBuilders.webAppContextSetup(context).build();
        mvc.perform(get("/api/bookings/admin/reports").header("Authorization","Bearer admin").param("eventId",event.toString()))
            .andExpect(status().isOk()).andExpect(jsonPath("$.events[0].title").value("HTTP Event"))
            .andExpect(jsonPath("$.events[0].categories[0].available").value(15));
        assertEquals("Bearer admin",authorization.get());
    }
}
