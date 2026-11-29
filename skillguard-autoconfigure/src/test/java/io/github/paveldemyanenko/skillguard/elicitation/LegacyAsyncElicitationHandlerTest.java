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
import io.modelcontextprotocol.server.McpAsyncServerExchange;
import io.modelcontextprotocol.spec.McpSchema.CallToolRequest;
import io.modelcontextprotocol.spec.McpSchema.ClientCapabilities;
import io.modelcontextprotocol.spec.McpSchema.ElicitResult;
import io.modelcontextprotocol.spec.McpSchema.TextContent;
import org.junit.jupiter.api.Test;
import org.springframework.core.io.DefaultResourceLoader;
import reactor.core.publisher.Mono;
import reactor.test.StepVerifier;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class LegacyAsyncElicitationHandlerTest {

	private static final SkillPrincipal PRINCIPAL = new SkillPrincipal("u", "finance", Set.of());

	private final SkillRegistry registry = new SkillRegistry(
			new DefaultSkillResourceLoader(new DefaultResourceLoader(), 131072),
			new DefaultSkillAccessAuthorizer(), new NoOpSkillPolicyValidator(), PolicyMode.OFF);

	private LegacyAsyncElicitationHandler handler(Duration timeout, UrlElicitationVerifier verifier) {
		return new LegacyAsyncElicitationHandler(this.registry, tc -> PRINCIPAL,
				new DefaultOperationContextSanitizer(500), new NoOpSkillMetrics(), new SkillAuditLogger(), verifier,
				timeout, UnsupportedElicitationPolicy.FAIL);
	}

	private McpAsyncServerExchange exchange(Mono<ElicitResult> response) {
		McpAsyncServerExchange exchange = mock(McpAsyncServerExchange.class);
		when(exchange.transportContext()).thenReturn(McpTransportContext.EMPTY);
		when(exchange.getClientCapabilities())
				.thenReturn(new ClientCapabilities(null, null, null, new ClientCapabilities.Elicitation()));
		when(exchange.createElicitation(any())).thenReturn(response);
		return exchange;
	}

	@Test
	void acceptedReturnsInstruction() {
		this.registry.register(SkillDefinition.builder("guard", "d").instruction("ASYNC INSTRUCTION").build());
		var handler = handler(Duration.ofSeconds(5), null);
		var exchange = exchange(Mono.just(new ElicitResult(ElicitResult.Action.ACCEPT, Map.of("confirmed", true))));
		StepVerifier.create(handler.handle(exchange, new CallToolRequest("guard", Map.of())))
				.assertNext(result -> assertThat(((TextContent) result.content().get(0)).text())
						.isEqualTo("ASYNC INSTRUCTION"))
				.verifyComplete();
	}

	@Test
	void timeoutIsFailClosed() {
		this.registry.register(SkillDefinition.builder("guard", "d").instruction("ASYNC INSTRUCTION").build());
		var handler = handler(Duration.ofMillis(200), null);
		var exchange = exchange(Mono.delay(Duration.ofSeconds(2))
				.thenReturn(new ElicitResult(ElicitResult.Action.ACCEPT, Map.of("confirmed", true))));
		StepVerifier.create(handler.handle(exchange, new CallToolRequest("guard", Map.of())))
				.assertNext(result -> {
					assertThat(result.isError()).isTrue();
					assertThat(((TextContent) result.content().get(0)).text()).contains("TIMEOUT");
				})
				.verifyComplete();
	}

	@Test
	void urlVerificationRunsOffEventLoop() {
		this.registry.register(SkillDefinition.builder("pay", "d").instruction("PAY")
				.elicitationStrategy(ElicitationStrategy.URL_REDIRECT)
				.confirmationUrlTemplate("https://x/{requestId}").build());
		var handler = handler(Duration.ofSeconds(5), (requestId, initiator) -> UrlVerification.matched());
		var exchange = exchange(Mono.just(new ElicitResult(ElicitResult.Action.ACCEPT, Map.of())));
		StepVerifier.create(handler.handle(exchange, new CallToolRequest("pay", Map.of())))
				.assertNext(result -> assertThat(((TextContent) result.content().get(0)).text()).isEqualTo("PAY"))
				.verifyComplete();
	}
}