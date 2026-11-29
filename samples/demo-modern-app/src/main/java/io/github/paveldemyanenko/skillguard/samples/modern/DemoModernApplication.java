package io.github.paveldemyanenko.skillguard.samples.modern;

import io.github.paveldemyanenko.skillguard.elicitation.UrlElicitationVerifier;
import io.github.paveldemyanenko.skillguard.elicitation.UrlVerification;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Bean;

/**
 * Demo-приложение Modern MCP (2026-07-28): Native Skills + MRTR Elicitation
 * (BOOLEAN_FORM, CHALLENGE_TEXT_FORM, URL_REDIRECT).
 *
 * <p><b>Не для продакшена:</b> URL-верификатор ниже — in-memory заглушка.
 * В продакшене замените бином интеграции с корпоративным сервисом подтверждений (SSO).
 */
@SpringBootApplication
public class DemoModernApplication {

	public static void main(String[] args) {
		SpringApplication.run(DemoModernApplication.class, args);
	}

	/**
	 * DEMO-заглушка: считает любое подтверждение завершённым и совпадающим с инициатором.
	 * Реальная реализация обязана криптографически сопоставлять пользователя SSO
	 * с инициатором MCP-запроса.
	 */
	@Bean
	UrlElicitationVerifier demoUrlElicitationVerifier() {
		return (requestId, initiator) -> UrlVerification.matched();
	}
}