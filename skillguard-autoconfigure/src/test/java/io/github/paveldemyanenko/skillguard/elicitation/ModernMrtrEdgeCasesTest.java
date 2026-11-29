package io.github.paveldemyanenko.skillguard.elicitation;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.HashMap;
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
import io.modelcontextprotocol.json.McpJsonDefaults;
import io.modelcontextprotocol.modern.McpSchema.CallToolRequest;
import io.modelcontextprotocol.modern.McpSchema.CallToolResult;
import io.modelcontextprotocol.modern.McpSchema.ElicitResult;
import io.modelcontextprotocol.modern.McpSchema.InputRequiredResult;
import io.modelcontextprotocol.modern.McpSchema.TextContent;
import io.modelcontextprotocol.modern.server.HmacRequestStateCodec;
import io.modelcontextprotocol.modern.server.McpRequestContext;
import io.modelcontextprotocol.modern.server.McpRequestContextTestFactory;
import org.junit.jupiter.api.Test;
import org.springframework.core.io.DefaultResourceLoader;

import static org.assertj.core.api.Assertions.assertThat;

class ModernMrtrEdgeCasesTest {

	private static final SkillPrincipal PRINCIPAL = new SkillPrincipal("u", "finance", Set.of());

	private final SkillRegistry registry = new SkillRegistry(
			new DefaultSkillResourceLoader(new DefaultResourceLoader(), 131072),
			new DefaultSkillAccessAuthorizer(), new NoOpSkillPolicyValidator(), PolicyMode.OFF);

	private ModernMrtrElicitationHandler handler(UrlElicitationVerifier verifier) {
		var codec = HmacRequestStateCodec.builder().key("0123456789abcdef0123456789abcdef".getBytes(StandardCharsets.UTF_8))
				.ttl(Duration.ofMinutes(5)).principalExtractor(tc -> PRINCIPAL.id())
				.jsonMapper(McpJsonDefaults.getMapper()).build();
		return new ModernMrtrElicitationHandler(this.registry, tc -> PRINCIPAL,
				new DefaultOperationContextSanitizer(500), codec, McpJsonDefaults.getMapper(),
				new NoOpSkillMetrics(), new SkillAuditLogger(), verifier);
	}

	private McpRequestContext ctx(String name) {
		return McpRequestContextTestFactory.create("tools/call", name, McpTransportContext.EMPTY);
	}

	private static String text(Object outcome) {
		return ((TextContent) ((CallToolResult) outcome).content().get(0)).text();
	}

	@Test
	void missingChallengeArgumentOnFirstRound() {
		this.registry.register(SkillDefinition.builder("c", "d").instruction("X")
				.elicitationStrategy(ElicitationStrategy.CHALLENGE_TEXT_FORM).challengeFieldName("f").build());
		Object result = handler(null).handle(ctx("c"), CallToolRequest.builder("c").build());
		assertThat(text(result)).contains("Missing required argument");
	}

	@Test
	void missingInputResponsesIsStateInvalid() {
		this.registry.register(SkillDefinition.builder("b", "d").instruction("X").build());
		var handler = handler(null);
		InputRequiredResult first = (InputRequiredResult) handler.handle(ctx("b"), CallToolRequest.builder("b").build());
		CallToolRequest second = CallToolRequest.builder("b").requestState(first.requestState()).build();
		assertThat(text(handler.handle(ctx("b"), second))).contains("STATE_INVALID");
	}

	@Test
	void urlPendingIsCancelled() {
		this.registry.register(SkillDefinition.builder("p", "d").instruction("X")
				.elicitationStrategy(ElicitationStrategy.URL_REDIRECT)
				.confirmationUrlTemplate("https://x/{requestId}").build());
		var handler = handler((id, p) -> UrlVerification.pending());
		InputRequiredResult first = (InputRequiredResult) handler.handle(ctx("p"), CallToolRequest.builder("p").build());
		CallToolRequest second = CallToolRequest.builder("p").requestState(first.requestState())
				.inputResponses(Map.of(ModernMrtrElicitationHandler.CONFIRMATION_KEY, ElicitResult.accept(Map.of())))
				.build();
		assertThat(text(handler.handle(ctx("p"), second))).contains("CANCELLED");
	}

	@Test
	void nullAndNonStringArgumentsHandled() {
		this.registry.register(SkillDefinition.builder("n", "d").instruction("X").build());
		var handler = handler(null);
		Map<String, Object> args = new HashMap<>();
		args.put("operationContext", 42);
		Object first = handler.handle(ctx("n"), CallToolRequest.builder("n").arguments(args).build());
		assertThat(first).isInstanceOf(InputRequiredResult.class);
		Object direct = handler.handle(ctx("n"), CallToolRequest.builder("n").arguments(null).build());
		assertThat(direct).isInstanceOf(InputRequiredResult.class);
	}

	@Test
	void garbageStateIsStateInvalid() {
		this.registry.register(SkillDefinition.builder("g", "d").instruction("X").build());
		CallToolRequest second = CallToolRequest.builder("g").requestState("not-a-valid-state")
				.inputResponses(Map.of(ModernMrtrElicitationHandler.CONFIRMATION_KEY,
						ElicitResult.accept(Map.of("confirmed", true))))
				.build();
		assertThat(text(handler(null).handle(ctx("g"), second))).contains("STATE_INVALID");
	}
}