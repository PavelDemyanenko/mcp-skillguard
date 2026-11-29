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
import io.modelcontextprotocol.server.McpAsyncServer;
import io.modelcontextprotocol.server.McpAsyncServerExchange;
import io.modelcontextprotocol.spec.McpSchema.CallToolRequest;
import io.modelcontextprotocol.spec.McpSchema.ClientCapabilities;
import io.modelcontextprotocol.spec.McpSchema.ElicitResult;
import io.modelcontextprotocol.spec.McpSchema.TextContent;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import org.springframework.beans.factory.support.StaticListableBeanFactory;
import org.springframework.core.io.DefaultResourceLoader;
import reactor.core.publisher.Mono;
import reactor.test.StepVerifier;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

@Timeout(60)
class LegacyAsyncEdgeCasesTest {

	private static final SkillPrincipal PRINCIPAL = new SkillPrincipal("u", "finance", Set.of());

	private final SkillRegistry registry = new SkillRegistry(
			new DefaultSkillResourceLoader(new DefaultResourceLoader(), 131072),
			new DefaultSkillAccessAuthorizer(), new NoOpSkillPolicyValidator(), PolicyMode.OFF);

	private LegacyAsyncElicitationHandler handler(UnsupportedElicitationPolicy policy,
			UrlElicitationVerifier verifier) {
		return new LegacyAsyncElicitationHandler(this.registry, tc -> PRINCIPAL,
				new DefaultOperationContextSanitizer(500), new NoOpSkillMetrics(), new SkillAuditLogger(), verifier,
				Duration.ofSeconds(5), policy);
	}

	private McpAsyncServerExchange exchange(Mono<ElicitResult> response, boolean supported) {
		McpAsyncServerExchange exchange = mock(McpAsyncServerExchange.class);
		when(exchange.transportContext()).thenReturn(McpTransportContext.EMPTY);
		when(exchange.getClientCapabilities()).thenReturn(supported
				? new ClientCapabilities(null, null, null, new ClientCapabilities.Elicitation()) : null);
		when(exchange.createElicitation(any())).thenReturn(response);
		return exchange;
	}

	private void register(ElicitationStrategy strategy, boolean requireConfirmation) {
		var builder = SkillDefinition.builder("guard", "d").instruction("INSTR")
				.elicitationStrategy(strategy).requireConfirmation(requireConfirmation);
		if (strategy == ElicitationStrategy.CHALLENGE_TEXT_FORM) {
			builder.challengeFieldName("targetRepo");
		}
		if (strategy == ElicitationStrategy.URL_REDIRECT) {
			builder.confirmationUrlTemplate("https://x/{requestId}");
		}
		this.registry.register(builder.build());
	}

	private static String text(io.modelcontextprotocol.spec.McpSchema.CallToolResult result) {
		return ((TextContent) result.content().get(0)).text();
	}

	@Test
	void unsupportedFail() {
		register(ElicitationStrategy.BOOLEAN_FORM, true);
		StepVerifier.create(handler(UnsupportedElicitationPolicy.FAIL, null)
				.handle(exchange(Mono.empty(), false), new CallToolRequest("guard", Map.of())))
				.assertNext(result -> assertThat(text(result)).contains("UNSUPPORTED_FAIL")).verifyComplete();
	}

	@Test
	void unsupportedSkipAndWarn() {
		register(ElicitationStrategy.BOOLEAN_FORM, true);
		for (var policy : new UnsupportedElicitationPolicy[] { UnsupportedElicitationPolicy.SKIP,
				UnsupportedElicitationPolicy.WARN }) {
			StepVerifier.create(handler(policy, null)
					.handle(exchange(Mono.empty(), false), new CallToolRequest("guard", Map.of())))
					.assertNext(result -> assertThat(text(result)).isEqualTo("INSTR")).verifyComplete();
		}
	}

	@Test
	void noConfirmationRequired() {
		register(ElicitationStrategy.BOOLEAN_FORM, false);
		StepVerifier.create(handler(UnsupportedElicitationPolicy.FAIL, null)
				.handle(exchange(Mono.empty(), false), new CallToolRequest("guard", Map.of())))
				.assertNext(result -> assertThat(text(result)).isEqualTo("INSTR")).verifyComplete();
	}

	@Test
	void declineMapsToDeclined() {
		register(ElicitationStrategy.BOOLEAN_FORM, true);
		StepVerifier.create(handler(UnsupportedElicitationPolicy.FAIL, null).handle(
				exchange(Mono.just(new ElicitResult(ElicitResult.Action.DECLINE, Map.of())), true),
				new CallToolRequest("guard", Map.of())))
				.assertNext(result -> assertThat(text(result)).contains("DECLINED")).verifyComplete();
	}

	@Test
	void challengeMismatchAndMissingArgument() {
		register(ElicitationStrategy.CHALLENGE_TEXT_FORM, true);
		StepVerifier.create(handler(UnsupportedElicitationPolicy.FAIL, null).handle(
				exchange(Mono.just(new ElicitResult(ElicitResult.Action.ACCEPT, Map.of("targetRepo", "wrong"))), true),
				new CallToolRequest("guard", Map.of("targetRepo", "right"))))
				.assertNext(result -> assertThat(text(result)).contains("CHALLENGE_MISMATCH")).verifyComplete();
		StepVerifier.create(handler(UnsupportedElicitationPolicy.FAIL, null)
				.handle(exchange(Mono.empty(), true), new CallToolRequest("guard", Map.of())))
				.assertNext(result -> assertThat(text(result)).contains("Missing required argument")).verifyComplete();
	}

	@Test
	void urlPendingAndMismatch() {
		register(ElicitationStrategy.URL_REDIRECT, true);
		StepVerifier.create(handler(UnsupportedElicitationPolicy.FAIL, (id, p) -> UrlVerification.pending()).handle(
				exchange(Mono.just(new ElicitResult(ElicitResult.Action.ACCEPT, Map.of())), true),
				new CallToolRequest("guard", Map.of())))
				.assertNext(result -> assertThat(text(result)).contains("CANCELLED")).verifyComplete();
		StepVerifier.create(handler(UnsupportedElicitationPolicy.FAIL, (id, p) -> UrlVerification.userMismatch())
				.handle(exchange(Mono.just(new ElicitResult(ElicitResult.Action.ACCEPT, Map.of())), true),
						new CallToolRequest("guard", Map.of())))
				.assertNext(result -> assertThat(text(result)).contains("URL_USER_MISMATCH")).verifyComplete();
	}

	@Test
	void urlDeclineMapsToDeclined() {
		register(ElicitationStrategy.URL_REDIRECT, true);
		StepVerifier.create(handler(UnsupportedElicitationPolicy.FAIL, (id, p) -> UrlVerification.matched()).handle(
				exchange(Mono.just(new ElicitResult(ElicitResult.Action.DECLINE, Map.of())), true),
				new CallToolRequest("guard", Map.of())))
				.assertNext(result -> assertThat(text(result)).contains("DECLINED")).verifyComplete();
	}

	@Test
	void elicitationErrorIsFailClosed() {
		register(ElicitationStrategy.BOOLEAN_FORM, true);
		StepVerifier.create(handler(UnsupportedElicitationPolicy.FAIL, null)
				.handle(exchange(Mono.error(new IllegalStateException("transport")), true),
						new CallToolRequest("guard", Map.of())))
				.assertNext(result -> assertThat(text(result)).contains("CANCELLED")).verifyComplete();
	}

	@Test
	void unknownSkillRejected() {
		StepVerifier.create(handler(UnsupportedElicitationPolicy.FAIL, null)
				.handle(exchange(Mono.empty(), true), new CallToolRequest("nope", Map.of())))
				.assertNext(result -> assertThat(text(result)).contains("Unknown skill")).verifyComplete();
	}

	@Test
	void asyncSynchronizerAddsRemovesAndNotifies() {
		this.registry.register(SkillDefinition.builder("initial", "d").instruction("x").build());
		McpAsyncServer server = mock(McpAsyncServer.class);
		when(server.addTool(any())).thenReturn(Mono.empty());
		when(server.removeTool(anyString())).thenReturn(Mono.empty());
		when(server.notifyToolsListChanged()).thenReturn(Mono.empty());
		StaticListableBeanFactory beanFactory = new StaticListableBeanFactory();
		beanFactory.addBean("mcpAsyncServer", server);

		new LegacyAsyncToolSynchronizer(this.registry, handler(UnsupportedElicitationPolicy.FAIL, null),
				beanFactory.getBeanProvider(McpAsyncServer.class), 500);

		this.registry.register(SkillDefinition.builder("added", "d").instruction("x").build());
		this.registry.unregister("initial");
		org.mockito.Mockito.verify(server, org.mockito.Mockito.timeout(2000).times(1)).addTool(any());
		org.mockito.Mockito.verify(server, org.mockito.Mockito.timeout(2000).times(1)).removeTool("initial");
	}
}