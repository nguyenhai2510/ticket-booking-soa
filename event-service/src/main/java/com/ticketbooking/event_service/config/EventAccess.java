package com.ticketbooking.event_service.config;

import com.ticketbooking.event_service.controller.*;
import org.springframework.context.annotation.*;
import org.springframework.web.servlet.config.annotation.*;
import org.springframework.web.servlet.HandlerInterceptor;
import org.springframework.web.method.HandlerMethod;
import jakarta.servlet.http.*;
import java.nio.charset.StandardCharsets;

@Configuration
public class EventAccess implements WebMvcConfigurer, HandlerInterceptor {

	private final byte[] key;

	public EventAccess(
			@org.springframework.beans.factory.annotation.Value("${eventpass.inventory.key:}") String secret) {
		key = secret.getBytes(StandardCharsets.UTF_8);
	}

	@Bean
	@org.springframework.cloud.client.loadbalancer.LoadBalanced
	public org.springframework.web.client.RestTemplate userSessions() {
		return new org.springframework.web.client.RestTemplate();
	}

	private int authorize(String bearer, boolean admin, HttpServletRequest request) {
		if (bearer == null || !bearer.startsWith("Bearer "))
			return 401;
		var headers = new org.springframework.http.HttpHeaders();
		headers.set("Authorization", bearer);
		try {
			var response = userSessions().exchange("http://user-service/api/users/me",
					org.springframework.http.HttpMethod.GET, new org.springframework.http.HttpEntity<Void>(headers),
					java.util.Map.class);
			var user = response.getBody();
			if (user == null || user.get("id") == null)
				return 401;
			try {
				request.setAttribute("eventpass.userId", java.util.UUID.fromString(user.get("id").toString()));
			}
			catch (IllegalArgumentException ex) {
				return 401;
			}
			return admin && !"ADMIN".equals(user.get("role")) ? 403 : 200;
		}
		catch (org.springframework.web.client.HttpClientErrorException ex) {
			return ex.getStatusCode().value() == 403 ? 403 : 401;
		}
		catch (org.springframework.web.client.RestClientException ex) {
			return 503;
		}
	}

	@Override
	public void addInterceptors(InterceptorRegistry registry) {
		registry.addInterceptor(this);
	}

	@Override
	public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
		if (!(handler instanceof HandlerMethod method))
			return true;
		int status = 200;
		if (InventoryController.class.isAssignableFrom(method.getBeanType())) {
			String value = request.getHeader("X-Inventory-Key");
			if (key.length < 32 || value == null
					|| !java.security.MessageDigest.isEqual(key, value.getBytes(StandardCharsets.UTF_8)))
				status = 403;
		}
		else if ((EventAdminController.class.isAssignableFrom(method.getBeanType()))
				|| (BrandingAdminController.class.isAssignableFrom(method.getBeanType()))
				|| (EventController.class.isAssignableFrom(method.getBeanType())
						&& !java.util.Set.of("GET", "HEAD").contains(request.getMethod()))) {
			status = authorize(request.getHeader("Authorization"), true, request);
		}
		if (status != 200)
			response.setStatus(status);
		return status == 200;
	}

}
