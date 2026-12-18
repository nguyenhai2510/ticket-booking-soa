package com.ticketbooking.api_gateway.config;

import org.springframework.cloud.gateway.server.mvc.filter.LoadBalancerFilterFunctions;
import org.springframework.cloud.gateway.server.mvc.handler.GatewayRouterFunctions;
import org.springframework.cloud.gateway.server.mvc.handler.HandlerFunctions;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.function.RouterFunction;
import org.springframework.web.servlet.function.ServerResponse;

import static org.springframework.cloud.gateway.server.mvc.predicate.GatewayRequestPredicates.path;

@Configuration
public class GatewayConfig {

	@Bean
	@org.springframework.cloud.client.loadbalancer.LoadBalanced
	public org.springframework.web.client.RestTemplate userSessions() {
		return new org.springframework.web.client.RestTemplate();
	}

	private int authorize(String bearer, boolean admin) {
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
			return admin && !"ADMIN".equals(user.get("role")) ? 403 : 200;
		}
		catch (org.springframework.web.client.HttpClientErrorException ex) {
			return ex.getStatusCode().value() == 403 ? 403 : 401;
		}
		catch (org.springframework.web.client.RestClientException ex) {
			return 503;
		}
	}

	private ServerResponse guard(org.springframework.web.servlet.function.ServerRequest request,
			org.springframework.web.servlet.function.HandlerFunction<ServerResponse> next) throws Exception {
		String path = request.path();
		boolean read = request.method() == org.springframework.http.HttpMethod.GET
				|| request.method() == org.springframework.http.HttpMethod.HEAD;
		if (read && path.startsWith("/api/events") && !path.matches("/api/events/admin(?:/.*)?"))
			return next.handle(request);
		if (request.method() == org.springframework.http.HttpMethod.POST
				&& path.matches("/api/users/(login|google|register|verify-email|forgot-password|reset-password)"))
			return next.handle(request);
		if (path.endsWith("/confirm-payment"))
			return ServerResponse.status(403).build();
		boolean admin = path.startsWith("/api/events") || (path.startsWith("/api/users")
				&& !path.matches("/api/users/(me|change-password|resend-verification)"));
		int status = authorize(request.headers().firstHeader("Authorization"), admin);
		return status == 200 ? next.handle(request) : ServerResponse.status(status).build();
	}

	@Bean
	public RouterFunction<ServerResponse> eventServiceRoutes() {
		return GatewayRouterFunctions.route("event-service-route")
			.route(path("/api/events/**"), HandlerFunctions.http())
			.filter(this::guard)
			.filter(LoadBalancerFilterFunctions.lb("event-service"))
			.build();
	}

	@Bean
	public RouterFunction<ServerResponse> bookingServiceRoutes() {
		return GatewayRouterFunctions.route("booking-service-route")
			.route(path("/api/bookings/**"), HandlerFunctions.http())
			.filter(this::guard)
			.filter(LoadBalancerFilterFunctions.lb("booking-service"))
			.build();
	}

	@Bean
	public RouterFunction<ServerResponse> sepayWebhookRoute() {
		return GatewayRouterFunctions.route("sepay-webhook-route")
			.route(path("/api/webhooks/sepay"), HandlerFunctions.http())
			.filter(LoadBalancerFilterFunctions.lb("booking-service"))
			.build();
	}

	@Bean
	public RouterFunction<ServerResponse> userServiceRoutes() {
		return GatewayRouterFunctions.route("user-service-route")
			.route(path("/api/users/**"), HandlerFunctions.http())
			.filter(this::guard)
			.filter(LoadBalancerFilterFunctions.lb("user-service"))
			.build();
	}

}
