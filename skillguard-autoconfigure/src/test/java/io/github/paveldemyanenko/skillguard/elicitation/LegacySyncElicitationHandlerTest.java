package io.github.paveldemyanenko.skillguard.elicitation;

import java.time.Duration;
import java.util.Map;
import java.util.Set;

import io.github.paveldemyanenko.skillguard.audit.SkillAuditLogger;
import io.github.paveldemyanenko.skillguard.core.DefaultSkillAccessAuthorizer;
import io.github.paveldemyanenko.skillguard.core.DefaultSkillResourceLoader;
import io.github.paveldemyanenko.skillguard.core.SkillDefinition;
import io.github.paveldemyanenko.skillguard.core.SkillPrincipal;
import io.github.paveldemyanenko.skillguard.core.SkillRegistry;
import io.github.paveldemyanenko.skillguard.metrics.NoOpSkillMetrics;
import io.github.paveldemyanenko.skillguard.policy.NoOpSkillPolicyValidator;
import io.github.paveldemyanenko.skillguard.policy.PolicyMode;
import io.modelcontextprotocol.common.McpTransportContext;
import io.modelcontextprotocol.server.McpSyncServerExchange;
import io.modelcontextprotocol.spec.McpSchema.CallToolRequest;
import io.modelcontextprotocol.spec.McpSchema.CallToolResult;
import io.modelcontextprotocol.spec.McpSchema.ClientCapabilities;
import io.modelcontextprotocol.spec.McpSchema.ElicitResult;
import io.modelcontextprotocol.spec.McpSchema.TextContent;
import org.junit.jupiter.api.Test;
import org.springframework.core.io.DefaultResourceLoader;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class LegacySyncElicitationHandlerTest {

	private static final SkillPrincipal PRINCIPAL = new SkillPrincipal("u", "finance", Set.of());

	private final SkillRegistry registry = new SkillRegistry(
			new DefaultSkillResourceLoader(new DefaultResourceLoader(), 131072),
			new DefaultSkillAccessAuthorizer(), new NoOpSkillPolicyValidator(), PolicyMode.OFF);

	private LegacySyncElicitationHandler handler(UnsupportedElicitationPolicy policy, Duration timeout,
			UrlElicitationVerifier verifier) {
		return new LegacySyncElicitationHandler(this.registry, tc -> PRINCIPAL,
				new DefaultOperationContextSanitizer(500), new NoOpSkillMetrics(), new SkillAuditLogger(), verifier,
				timeout, policy);
	}

	private McpSyncServerExchange exchange(ElicitResult response, boolean supportsElicitation) {
		McpSyncServerExchange exchange = mock(McpSyncServerExchange.class);
		when(exchange.transportContext()).thenReturn(McpTransportContext.EMPTY);
		when(exchange.getClientCapabilities()).thenReturn(supportsElicitation
				? new ClientCapabilities(null, null, null, new ClientCapabilities.Elicitation()) : null);
		when(exchange.createElicitation(any())).thenReturn(response);
		return exchange;
	}

	private void registerSkill(ElicitationStrategy strategy) {
		var builder = SkillDefinition.builder("guard", "d").instruction("LEGACY INSTRUCTION")
				.elicitationStrategy(strategy);
		if (strategy == ElicitationStrategy.CHALLENGE_TEXT_FORM) {
			builder.challengeFieldName("targetRepo");
		}
		if (strategy == ElicitationStrategy.URL_REDIRECT) {
			builder.confirmationUrlTemplate("https://x/{requestId}");
		}
		this.registry.register(builder.build());
	}

	private static String text(CallToolResult result) {
		return ((TextContent) result.content().get(0)).text();
	}

	@Test
	void acceptedReturnsInstruction() {
		registerSkill(ElicitationStrategy.BOOLEAN_FORM);
		var handler = handler(UnsupportedElicitationPolicy.FAIL, Duration.ofSeconds(5), null);
		var exchange = exchange(new ElicitResult(ElicitResult.Action.ACCEPT, Map.of("confirmed", true)), true);
		CallToolResult result = handler.handle(exchange, new CallToolRequest("guard", Map.of()));
		assertThat(text(result)).isEqualTo("LEGACY INSTRUCTION");
	}

	@Test
	void unsupportedFailIsFailClosed() {
		registerSkill(ElicitationStrategy.BOOLEAN_FORM);
		var handler = handler(UnsupportedElicitationPolicy.FAIL, Duration.ofSeconds(5), null);
		CallToolResult result = handler.handle(exchange(null, false), new CallToolRequest("guard", Map.of()));
		assertThat(result.isError()).isTrue();
		assertThat(text(result)).contains("UNSUPPORTED_FAIL");
	}

	@Test
	void unsupportedSkipReturnsInstruction() {
		registerSkill(ElicitationStrategy.BOOLEAN_FORM);
		var handler = handler(UnsupportedElicitationPolicy.SKIP, Duration.ofSeconds(5), null);
		CallToolResult result = handler.handle(exchange(null, false), new CallToolRequest("guard", Map.of()));
		assertThat(text(result)).isEqualTo("LEGACY INSTRUCTION");
	}

	@Test
	void unsupportedWarnReturnsInstruction() {
		registerSkill(ElicitationStrategy.BOOLEAN_FORM);
		var handler = handler(UnsupportedElicitationPolicy.WARN, Duration.ofSeconds(5), null);
		CallToolResult result = handler.handle(exchange(null, false), new CallToolRequest("guard", Map.of()));
		assertThat(text(result)).isEqualTo("LEGACY INSTRUCTION");
	}

	@Test
	void timeoutIsFailClosed() {
		registerSkill(ElicitationStrategy.BOOLEAN_FORM);
		var handler = handler(UnsupportedElicitationPolicy.FAIL, Duration.ofMillis(200), null);
		McpSyncServerExchange exchange = exchange(null, true);
		when(exchange.createElicitation(any())).thenAnswer(invocation -> {
			Thread.sleep(2000);
			return new ElicitResult(ElicitResult.Action.ACCEPT, Map.of("confirmed", true));
		});
		CallToolResult result = handler.handle(exchange, new CallToolRequest("guard", Map.of()));
		assertThat(result.isError()).isTrue();
		assertThat(text(result)).contains("TIMEOUT");
	}

	@Test
	void challengeMismatchIsFailClosed() {
		registerSkill(ElicitationStrategy.CHALLENGE_TEXT_FORM);
		var handler = handler(UnsupportedElicitationPolicy.FAIL, Duration.ofSeconds(5), null);
		var exchange = exchange(new ElicitResult(ElicitResult.Action.ACCEPT, Map.of("targetRepo", "wrong")), true);
		CallToolResult result = handler.handle(exchange,
				new CallToolRequest("guard", Map.of("targetRepo", "core-db")));
		assertThat(text(result)).contains("CHALLENGE_MISMATCH");
	}

	@Test
	void urlUserMismatchIsFailClosed() {
		registerSkill(ElicitationStrategy.URL_REDIRECT);
		var handler = handler(UnsupportedElicitationPolicy.FAIL, Duration.ofSeconds(5),
				(requestId, initiator) -> UrlVerification.userMismatch());
		var exchange = exchange(new ElicitResult(ElicitResult.Action.ACCEPT, Map.of()), true);
		CallToolResult result = handler.handle(exchange, new CallToolRequest("guard", Map.of()));
		assertThat(text(result)).contains("URL_USER_MISMATCH");
	}

	@Test
	void unknownSkillRejected() {
		var handler = handler(UnsupportedElicitationPolicy.FAIL, Duration.ofSeconds(5), null);
		CallToolResult result = handler.handle(exchange(null, true), new CallToolRequest("nope", Map.of()));
		assertThat(text(result)).contains("Unknown skill");
	}
}