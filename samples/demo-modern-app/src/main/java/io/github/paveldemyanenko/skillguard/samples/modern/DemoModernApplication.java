package io.github.paveldemyanenko.skillguard.samples.modern;

import io.github.paveldemyanenko.skillguard.elicitation.UrlElicitationVerifier;
import io.github.paveldemyanenko.skillguard.elicitation.UrlVerification;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Bean;

/**
 * Modern MCP demo application (2026-07-28): Native Skills + MRTR Elicitation
 * (BOOLEAN_FORM, CHALLENGE_TEXT_FORM, URL_REDIRECT).
 *
 * <p><b>Not for production:</b> the URL verifier below is an in-memory stub.
 * In production replace it with a bean integrating your corporate confirmation service (SSO).
 */
@SpringBootApplication
public class DemoModernApplication {

	public static void main(String[] args) {
		SpringApplication.run(DemoModernApplication.class, args);
	}

	/**
	 * DEMO stub: treats every confirmation as completed and matching the initiator.
	 * A real implementation must cryptographically match the SSO user
	 * against the MCP request initiator.
	 */
	@Bean
	UrlElicitationVerifier demoUrlElicitationVerifier() {
		return (requestId, initiator) -> UrlVerification.matched();
	}
}