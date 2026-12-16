package com.ticketbooking.user_service.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.MailException;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.scheduling.annotation.Async;
import org.springframework.scheduling.annotation.EnableAsync;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionalEventListener;

@Component
@EnableAsync
public class AccountMailer {

	private static final Logger log = LoggerFactory.getLogger(AccountMailer.class);

	private final JavaMailSender sender;

	private final String from;

	private final String webUrl;

	public AccountMailer(JavaMailSender sender, @Value("${eventpass.mail.from:no-reply@eventpass.test}") String from,
			@Value("${eventpass.web.url:http://localhost:5173}") String webUrl) {
		this.sender = sender;
		this.from = from;
		this.webUrl = webUrl.replaceAll("/+$", "");
	}

	@Async
	@TransactionalEventListener
	public void send(AccountLinks.Mail mail) {
		var message = new SimpleMailMessage();
		message.setTo(mail.email());
		message.setFrom(from);
		message.setSubject(mail.subject());
		message.setText(mail.subject() + "\n\n" + webUrl + "/" + mail.path() + "#token=" + mail.token()
				+ "\n\nLiên kết dùng một lần, có hiệu lực trong " + mail.minutes()
				+ " phút. Nếu bạn không yêu cầu, hãy bỏ qua thư này.");
		try {
			sender.send(message);
		}
		catch (MailException error) {
			log.warn("Account email delivery failed ({})", error.getClass().getSimpleName());
		}
	}

}
