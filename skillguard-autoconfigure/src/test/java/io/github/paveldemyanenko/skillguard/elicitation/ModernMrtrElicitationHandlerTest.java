package io.github.paveldemyanenko.skillguard.elicitation;

import java.nio.charset.StandardCharsets;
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
import io.modelcontextprotocol.json.McpJsonDefaults;
import io.modelcontextprotocol.modern.McpSchema.CallToolRequest;
import io.modelcontextprotocol.modern.McpSchema.CallToolResult;
import io.modelcontextprotocol.modern.McpSchema.ElicitResult;
import io.modelcontextprotocol.modern.McpSchema.InputRequiredResult;
import io.modelcontextprotocol.modern.McpSchema.TextContent;
import io.modelcontextprotocol.modern.server.HmacRequestStateCodec;
import io.modelcontextprotocol.modern.server.McpRequestContext;
import io.modelcontextprotocol.modern.server.McpRequestContextTestFactory;
import io.modelcontextprotocol.modern.server.RequestStateCodec;
import org.junit.jupiter.api.Test;
import org.springframework.core.io.DefaultResourceLoader;

import static org.assertj.core.api.Assertions.assertThat;

class ModernMrtrElicitationHandlerTest {

	private static final String SECRET = "0123456789abcdef0123456789abcdef";

	private static final SkillPrincipal PRINCIPAL = new SkillPrincipal("user-1", "finance", Set.of());

	private final SkillRegistry registry = new SkillRegistry(
			new DefaultSkillResourceLoader(new DefaultResourceLoader(), 131072),
			new DefaultSkillAccessAuthorizer(), new NoOpSkillPolicyValidator(), PolicyMode.OFF);

	private RequestStateCodec codec(Duration ttl) {
		return HmacRequestStateCodec.builder().key(SECRET.getBytes(StandardCharsets.UTF_8)).ttl(ttl)
				.principalExtractor(tc -> PRINCIPAL.id()).jsonMapper(McpJsonDefaults.getMapper()).build();
	}

	private ModernMrtrElicitationHandler handler(RequestStateCodec codec, UrlElicitationVerifier verifier) {
		return new ModernMrtrElicitationHandler(this.registry, tc -> PRINCIPAL,
				new DefaultOperationContextSanitizer(500), codec, McpJsonDefaults.getMapper(),
				new NoOpSkillMetrics(), new SkillAuditLogger(), verifier);
	}

	private McpRequestContext ctx(String skillName) {
		return McpRequestContextTestFactory.create("tools/call", skillName, McpTransportContext.EMPTY);
	}

	private void registerBooleanSkill() {
		this.registry.register(SkillDefinition.builder("sql-guard", "desc").instruction("SECRET INSTRUCTION")
				.elicitationStrategy(ElicitationStrategy.BOOLEAN_FORM).build());
	}

	private static String text(Object outcome) {
		assertThat(outcome).isInstanceOf(CallToolResult.class);
		CallToolResult result = (CallToolResult) outcome;
		return ((TextContent) result.content().get(0)).text();
	}

	@Test
	void twoRoundBooleanFormAccepted() {
		registerBooleanSkill();
		ModernMrtrElicitationHandler handler = handler(codec(Duration.ofMinutes(5)), null);

		Object first = handler.handle(ctx("sql-guard"), CallToolRequest.builder("sql-guard").build());
		assertThat(first).isInstanceOf(InputRequiredResult.class);
		InputRequiredResult inputRequired = (InputRequiredResult) first;
		assertThat(inputRequired.requestState()).isNotBlank();
		assertThat(inputRequired.inputRequests()).containsKey(ModernMrtrElicitationHandler.CONFIRMATION_KEY);

		CallToolRequest second = CallToolRequest.builder("sql-guard").requestState(inputRequired.requestState())
				.inputResponses(Map.of(ModernMrtrElicitationHandler.CONFIRMATION_KEY,
						ElicitResult.accept(Map.of("confirmed", true))))
				.build();
		Object result = handler.handle(ctx("sql-guard"), second);
		assertThat(text(result)).isEqualTo("SECRET INSTRUCTION");
		assertThat(((CallToolResult) result).isError()).isFalse();
	}

	@Test
	void confirmedFalseIsFailClosed() {
		registerBooleanSkill();
		ModernMrtrElicitationHandler handler = handler(codec(Duration.ofMinutes(5)), null);
		InputRequiredResult first = (InputRequiredResult) handler.handle(ctx("sql-guard"),
				CallToolRequest.builder("sql-guard").build());
		CallToolRequest second = CallToolRequest.builder("sql-guard").requestState(first.requestState())
				.inputResponses(Map.of(ModernMrtrElicitationHandler.CONFIRMATION_KEY,
						ElicitResult.accept(Map.of("confirmed", false))))
				.build();
		Object result = handler.handle(ctx("sql-guard"), second);
		assertThat(((CallToolResult) result).isError()).isTrue();
		assertThat(text(result)).contains("CONFIRMED_FALSE").doesNotContain("SECRET INSTRUCTION");
	}

	@Test
	void declineAndCancelAreFailClosed() {
		registerBooleanSkill();
		ModernMrtrElicitationHandler handler = handler(codec(Duration.ofMinutes(5)), null);
		for (ElicitResult response : new ElicitResult[] { ElicitResult.decline(), ElicitResult.cancel() }) {
			InputRequiredResult first = (InputRequiredResult) handler.handle(ctx("sql-guard"),
					CallToolRequest.builder("sql-guard").build());
			CallToolRequest second = CallToolRequest.builder("sql-guard").requestState(first.requestState())
					.inputResponses(Map.of(ModernMrtrElicitationHandler.CONFIRMATION_KEY, response)).build();
			Object result = handler.handle(ctx("sql-guard"), second);
			assertThat(((CallToolResult) result).isError()).isTrue();
			assertThat(text(result)).doesNotContain("SECRET INSTRUCTION");
		}
	}

	@Test
	void challengeMatchAndMismatch() {
		this.registry.register(SkillDefinition.builder("repo-guard", "desc").instruction("CHALLENGE INSTRUCTION")
				.elicitationStrategy(ElicitationStrategy.CHALLENGE_TEXT_FORM).challengeFieldName("targetRepo")
				.build());
		ModernMrtrElicitationHandler handler = handler(codec(Duration.ofMinutes(5)), null);
		InputRequiredResult first = (InputRequiredResult) handler.handle(ctx("repo-guard"),
				CallToolRequest.builder("repo-guard").arguments(Map.of("targetRepo", "core-db")).build());

		CallToolRequest match = CallToolRequest.builder("repo-guard").requestState(first.requestState())
				.arguments(Map.of("targetRepo", "core-db"))
				.inputResponses(Map.of(ModernMrtrElicitationHandler.CONFIRMATION_KEY,
						ElicitResult.accept(Map.of("targetRepo", "core-db"))))
				.build();
		assertThat(text(handler.handle(ctx("repo-guard"), match))).isEqualTo("CHALLENGE INSTRUCTION");

		CallToolRequest mismatch = CallToolRequest.builder("repo-guard").requestState(first.requestState())
				.arguments(Map.of("targetRepo", "core-db"))
				.inputResponses(Map.of(ModernMrtrElicitationHandler.CONFIRMATION_KEY,
						ElicitResult.accept(Map.of("targetRepo", "wrong-db"))))
				.build();
		Object result = handler.handle(ctx("repo-guard"), mismatch);
		assertThat(text(result)).contains("CHALLENGE_MISMATCH").doesNotContain("CHALLENGE INSTRUCTION");
	}

	@Test
	void tamperedStateRejected() {
		registerBooleanSkill();
		ModernMrtrElicitationHandler handler = handler(codec(Duration.ofMinutes(5)), null);
		InputRequiredResult first = (InputRequiredResult) handler.handle(ctx("sql-guard"),
				CallToolRequest.builder("sql-guard").build());
		String tampered = first.requestState().substring(0, first.requestState().length() - 2) + "xx";
		CallToolRequest second = CallToolRequest.builder("sql-guard").requestState(tampered)
				.inputResponses(Map.of(ModernMrtrElicitationHandler.CONFIRMATION_KEY,
						ElicitResult.accept(Map.of("confirmed", true))))
				.build();
		Object result = handler.handle(ctx("sql-guard"), second);
		assertThat(text(result)).contains("STATE_INVALID");
	}

	@Test
	void expiredStateRejected() {
		registerBooleanSkill();
		ModernMrtrElicitationHandler handler = handler(codec(Duration.ofSeconds(-1)), null);
		InputRequiredResult first = (InputRequiredResult) handler.handle(ctx("sql-guard"),
				CallToolRequest.builder("sql-guard").build());
		CallToolRequest second = CallToolRequest.builder("sql-guard").requestState(first.requestState())
				.inputResponses(Map.of(ModernMrtrElicitationHandler.CONFIRMATION_KEY,
						ElicitResult.accept(Map.of("confirmed", true))))
				.build();
		Object result = handler.handle(ctx("sql-guard"), second);
		assertThat(text(result)).contains("STATE_EXPIRED");
	}

	@Test
	void contextChangeBetweenRoundsRejected() {
		registerBooleanSkill();
		ModernMrtrElicitationHandler handler = handler(codec(Duration.ofMinutes(5)), null);
		InputRequiredResult first = (InputRequiredResult) handler.handle(ctx("sql-guard"),
				CallToolRequest.builder("sql-guard").arguments(Map.of("operationContext", "original")).build());
		CallToolRequest second = CallToolRequest.builder("sql-guard").requestState(first.requestState())
				.arguments(Map.of("operationContext", "substituted"))
				.inputResponses(Map.of(ModernMrtrElicitationHandler.CONFIRMATION_KEY,
						ElicitResult.accept(Map.of("confirmed", true))))
				.build();
		Object result = handler.handle(ctx("sql-guard"), second);
		assertThat(text(result)).contains("STATE_INVALID");
	}

	@Test
	void crossSkillReplayRejected() {
		registerBooleanSkill();
		this.registry.register(SkillDefinition.builder("other-skill", "desc").instruction("OTHER").build());
		ModernMrtrElicitationHandler handler = handler(codec(Duration.ofMinutes(5)), null);
		InputRequiredResult first = (InputRequiredResult) handler.handle(ctx("sql-guard"),
				CallToolRequest.builder("sql-guard").build());
		CallToolRequest second = CallToolRequest.builder("other-skill").requestState(first.requestState())
				.inputResponses(Map.of(ModernMrtrElicitationHandler.CONFIRMATION_KEY,
						ElicitResult.accept(Map.of("confirmed", true))))
				.build();
		Object result = handler.handle(ctx("other-skill"), second);
		assertThat(((CallToolResult) result).isError()).isTrue();
		assertThat(text(result)).doesNotContain("SECRET INSTRUCTION");
	}

	@Test
	void noConfirmationRequiredReturnsInstructionDirectly() {
		this.registry.register(SkillDefinition.builder("open-skill", "desc").instruction("OPEN")
				.requireConfirmation(false).build());
		ModernMrtrElicitationHandler handler = handler(codec(Duration.ofMinutes(5)), null);
		Object result = handler.handle(ctx("open-skill"), CallToolRequest.builder("open-skill").build());
		assertThat(text(result)).isEqualTo("OPEN");
	}

	@Test
	void invisibleSkillDoesNotRevealExistence() {
		this.registry.register(SkillDefinition.builder("scoped", "desc").instruction("X")
				.allowedTenants(Set.of("other-tenant")).build());
		ModernMrtrElicitationHandler handler = handler(codec(Duration.ofMinutes(5)), null);
		Object result = handler.handle(ctx("scoped"), CallToolRequest.builder("scoped").build());
		assertThat(text(result)).contains("Unknown skill");
	}

	@Test
	void urlRedirectVerifiesUser() {
		this.registry.register(SkillDefinition.builder("payment", "desc").instruction("PAYMENT INSTRUCTION")
				.elicitationStrategy(ElicitationStrategy.URL_REDIRECT)
				.confirmationUrlTemplate("https://confirm.example/{requestId}").build());
		UrlElicitationVerifier matched = (requestId, initiator) -> UrlVerification.matched();
		ModernMrtrElicitationHandler handler = handler(codec(Duration.ofMinutes(5)), matched);
		InputRequiredResult first = (InputRequiredResult) handler.handle(ctx("payment"),
				CallToolRequest.builder("payment").build());
		assertThat(first.inputRequests()).containsKey(ModernMrtrElicitationHandler.CONFIRMATION_KEY);
		CallToolRequest second = CallToolRequest.builder("payment").requestState(first.requestState())
				.inputResponses(Map.of(ModernMrtrElicitationHandler.CONFIRMATION_KEY, ElicitResult.accept(Map.of())))
				.build();
		assertThat(text(handler.handle(ctx("payment"), second))).isEqualTo("PAYMENT INSTRUCTION");
	}

	@Test
	void urlUserMismatchIsFailClosed() {
		this.registry.register(SkillDefinition.builder("payment", "desc").instruction("PAYMENT INSTRUCTION")
				.elicitationStrategy(ElicitationStrategy.URL_REDIRECT)
				.confirmationUrlTemplate("https://confirm.example/{requestId}").build());
		UrlElicitationVerifier mismatch = (requestId, initiator) -> UrlVerification.userMismatch();
		ModernMrtrElicitationHandler handler = handler(codec(Duration.ofMinutes(5)), mismatch);
		InputRequiredResult first = (InputRequiredResult) handler.handle(ctx("payment"),
				CallToolRequest.builder("payment").build());
		CallToolRequest second = CallToolRequest.builder("payment").requestState(first.requestState())
				.inputResponses(Map.of(ModernMrtrElicitationHandler.CONFIRMATION_KEY, ElicitResult.accept(Map.of())))
				.build();
		Object result = handler.handle(ctx("payment"), second);
		assertThat(text(result)).contains("URL_USER_MISMATCH").doesNotContain("PAYMENT INSTRUCTION");
	}

	@Test
	void operationContextSanitizedBeforeBinding() {
		registerBooleanSkill();
		ModernMrtrElicitationHandler handler = handler(codec(Duration.ofMinutes(5)), null);
		InputRequiredResult first = (InputRequiredResult) handler.handle(ctx("sql-guard"),
				CallToolRequest.builder("sql-guard").arguments(Map.of("operationContext", "drop\u200B table")).build());
		CallToolRequest second = CallToolRequest.builder("sql-guard").requestState(first.requestState())
				.arguments(Map.of("operationContext", "drop table"))
				.inputResponses(Map.of(ModernMrtrElicitationHandler.CONFIRMATION_KEY,
						ElicitResult.accept(Map.of("confirmed", true))))
				.build();
		assertThat(text(handler.handle(ctx("sql-guard"), second))).isEqualTo("SECRET INSTRUCTION");
	}
}