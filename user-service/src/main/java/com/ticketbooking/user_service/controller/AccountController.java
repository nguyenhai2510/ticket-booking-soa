package com.ticketbooking.user_service.controller;

import com.ticketbooking.user_service.service.AccountLinks;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.security.Principal;
import java.util.UUID;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/users")
public class AccountController {

	private final AccountLinks links;

	public AccountController(AccountLinks links) {
		this.links = links;
	}

	public record Email(@NotBlank @jakarta.validation.constraints.Email @Size(max = 255) String email) {
	}

	public record Link(@NotBlank @Size(max = 128) String token) {
	}

	public record Reset(@NotBlank @Size(max = 128) String token, @NotBlank @Size(min = 6, max = 72) String password) {
	}

	public record Change(@NotBlank String currentPassword, @NotBlank @Size(min = 6, max = 72) String password) {
	}

	@PostMapping("/verify-email")
	public void verify(@Valid @RequestBody Link request) {
		links.verify(request.token());
	}

	@PostMapping("/resend-verification")
	public void resend(Principal principal) {
		links.resend(UUID.fromString(principal.getName()));
	}

	@PostMapping("/forgot-password")
	public void forgot(@Valid @RequestBody Email request) {
		links.forgot(request.email());
	}

	@PostMapping("/reset-password")
	public void reset(@Valid @RequestBody Reset request) {
		links.reset(request.token(), request.password());
	}

	@PostMapping("/change-password")
	public void change(Principal principal, @Valid @RequestBody Change request) {
		links.change(UUID.fromString(principal.getName()), request.currentPassword(), request.password());
	}

}
