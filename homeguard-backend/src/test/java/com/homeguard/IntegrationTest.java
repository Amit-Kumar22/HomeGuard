package com.homeguard;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import com.homeguard.notifications.PushSender;

/** Full application against a real MySQL container. All such tests share one context. */
@Target(ElementType.TYPE)
@Retention(RetentionPolicy.RUNTIME)
@SpringBootTest(properties = { "homeguard.jwt.secret=test-only-secret-that-is-long-enough-123456",
		"homeguard.registration.setup-code=test-setup-code", "homeguard.jobs.interval=1h", "homeguard.mail.from=noreply@example.com" })
@AutoConfigureMockMvc
@Import({ TestcontainersConfiguration.class, MutableClock.Config.class })
@MockitoBean(types = { JavaMailSender.class, PushSender.class })
public @interface IntegrationTest {

}
