package com.homeguard.auth;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.MailException;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionalEventListener;

/** Runs after commit and off the request thread, so timing does not reveal registered emails. */
@Component
class PasswordResetMailer {

	private static final Logger log = LoggerFactory.getLogger(PasswordResetMailer.class);

	private final JavaMailSender mail;

	private final String from;

	PasswordResetMailer(JavaMailSender mail, @Value("${homeguard.mail.from}") String from) {
		this.mail = mail;
		this.from = from;
	}

	@Async
	@TransactionalEventListener
	void send(PasswordResetService.ResetCodeCreated event) {
		SimpleMailMessage message = new SimpleMailMessage();
		message.setFrom(from);
		message.setTo(event.email());
		message.setSubject("Your HomeGuard password reset code");
		message.setText("""
				Your HomeGuard reset code is %s

				It works for %d minutes. If you did not ask for this, ignore this email.
				""".formatted(event.code(), PasswordResetService.VALID_FOR.toMinutes()));
		try {
			mail.send(message);
		}
		catch (MailException ex) {
			log.error("Password reset email could not be sent", ex);
		}
	}

}
