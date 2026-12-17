package com.ticketbooking.user_service.config;

import com.ticketbooking.user_service.repository.UserRepository;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.server.resource.InvalidBearerTokenException;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import java.util.List;
import java.util.UUID;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;

@Configuration
@EnableWebSecurity
public class SecurityConfig {

	@Bean
	public SecurityFilterChain filterChain(HttpSecurity http, SessionTokens tokens, UserRepository users)
			throws Exception {
		http.csrf(csrf -> csrf.disable())
			.sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
			.authorizeHttpRequests(auth -> auth
				.requestMatchers(HttpMethod.POST, "/api/users/login", "/api/users/google", "/api/users/register",
						"/api/users/verify-email", "/api/users/forgot-password", "/api/users/reset-password")
				.permitAll()
				.requestMatchers(HttpMethod.POST, "/api/users/resend-verification", "/api/users/change-password")
				.authenticated()
				.requestMatchers(HttpMethod.GET, "/api/users/me")
				.authenticated()
				.requestMatchers("/api/users", "/api/users/**")
				.hasRole("ADMIN")
				.anyRequest()
				.denyAll())
			.oauth2ResourceServer(
					resource -> resource.jwt(jwt -> jwt.decoder(tokens.decoder()).jwtAuthenticationConverter(token -> {
						var account = users.findById(UUID.fromString(token.getSubject()))
							.orElseThrow(() -> new InvalidBearerTokenException("Account unavailable"));
						Number version = token.getClaim("version");
						if (account.isLocked() || version == null
								|| version.intValue() != account.getSessionVersion()) {
							throw new InvalidBearerTokenException("Session revoked");
						}
						var role = new SimpleGrantedAuthority("ROLE_" + account.getRole());
						return new JwtAuthenticationToken(token, List.of(role));
					})));
		return http.build();
	}

	@Bean
	public PasswordEncoder passwordEncoder() {
		return new BCryptPasswordEncoder();
	}

}
