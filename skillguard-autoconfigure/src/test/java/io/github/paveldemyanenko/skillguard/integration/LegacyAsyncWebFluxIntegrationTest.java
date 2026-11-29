package io.github.paveldemyanenko.skillguard.integration;

import java.time.Duration;
import java.util.Map;

import io.modelcontextprotocol.client.McpClient;
import io.modelcontextprotocol.client.McpAsyncClient;
import io.modelcontextprotocol.client.transport.HttpClientStreamableHttpTransport;
import io.modelcontextprotocol.spec.McpSchema.CallToolRequest;
import io.modelcontextprotocol.spec.McpSchema.ElicitResult;
import io.modelcontextprotocol.spec.McpSchema.TextContent;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.EnableAutoConfiguration;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Configuration;
import reactor.blockhound.BlockHound;
import reactor.core.publisher.Mono;
import reactor.test.StepVerifier;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Интеграционный тест Legacy Async WebFlux (2025-11-25) с BlockHound:
 * отсутствие блокировок event loop при elicitation-потоке.
 */
@SpringBootTest(classes = LegacyAsyncWebFluxIntegrationTest.TestApp.class,
		webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
		properties = {
				"spring.autoconfigure.exclude=org.springframework.ai.mcp.server.webmvc.autoconfigure.McpServerStreamableHttpWebMvcAutoConfiguration",
				"spring.main.web-application-type=reactive",
				"spring.ai.mcp.server.protocol=STREAMABLE",
				"spring.ai.mcp.server.type=ASYNC",
				"mcp.skill.elicitation-timeout=10s",
				"mcp.skill.skills[0].name=sql-guard",
				"mcp.skill.skills[0].description=Safe destructive SQL",
				"mcp.skill.skills[0].instruction=SQL GUARD INSTRUCTION" })
class LegacyAsyncWebFluxIntegrationTest {

	@LocalServerPort
	private int port;

	@BeforeAll
	static void installBlockHound() {
		try {
			BlockHound.install(builder -> builder
					// UUID/SecureRandom (чтение /dev/urandom) — известный блокирующий примитив JDK,
					// используемый SDK-транспортом для session/stream-id при initialize.
					// Код стартера в async-режиме выполняется на boundedElastic (см. AsyncSkillToolRepository),
					// поэтому whitelist не скрывает блокировки в коде стартера.
					.allowBlockingCallsInside("java.util.UUID", "randomUUID"));
		}
		catch (IllegalStateException ex) {
			// BlockHound 1.0.19 не инструментует JDK 22+; CI прогоняет проверку блокировок на Java 21
			System.err.println("BlockHound instrumentation unavailable on this JDK: " + ex.getMessage());
		}
	}

	@Test
	void asyncElicitationFlowWithoutBlocking() {
		McpAsyncClient client = McpClient
				.async(HttpClientStreamableHttpTransport.builder("http://localhost:" + this.port).endpoint("/mcp")
						.build())
				.elicitation(request -> Mono
						.just(new ElicitResult(ElicitResult.Action.ACCEPT, Map.of("confirmed", true))))
				.build();
		client.initialize().block(Duration.ofSeconds(10));

		StepVerifier.create(client.callTool(new CallToolRequest("sql-guard", Map.of())))
				.assertNext(result -> {
					assertThat(result.isError()).isFalse();
					assertThat(((TextContent) result.content().get(0)).text()).isEqualTo("SQL GUARD INSTRUCTION");
				})
				.verifyComplete();
	}

	@Test
	void asyncDeclineIsFailClosed() {
		McpAsyncClient client = McpClient
				.async(HttpClientStreamableHttpTransport.builder("http://localhost:" + this.port).endpoint("/mcp")
						.build())
				.elicitation(request -> Mono.just(new ElicitResult(ElicitResult.Action.DECLINE, Map.of())))
				.build();
		client.initialize().block(Duration.ofSeconds(10));

		StepVerifier.create(client.callTool(new CallToolRequest("sql-guard", Map.of())))
				.assertNext(result -> {
					assertThat(result.isError()).isTrue();
					assertThat(((TextContent) result.content().get(0)).text()).contains("DECLINED")
							.doesNotContain("SQL GUARD INSTRUCTION");
				})
				.verifyComplete();
	}

	@Configuration(proxyBeanMethods = false)
	@EnableAutoConfiguration
	static class TestApp {
	}
}