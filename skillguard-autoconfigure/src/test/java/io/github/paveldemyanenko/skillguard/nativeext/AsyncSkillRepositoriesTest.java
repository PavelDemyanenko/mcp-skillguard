package io.github.paveldemyanenko.skillguard.nativeext;

import java.util.List;
import java.util.Set;

import io.github.paveldemyanenko.skillguard.audit.SkillAuditLogger;
import io.github.paveldemyanenko.skillguard.core.DefaultSkillAccessAuthorizer;
import io.github.paveldemyanenko.skillguard.core.DefaultSkillResourceLoader;
import io.github.paveldemyanenko.skillguard.core.SkillDefinition;
import io.github.paveldemyanenko.skillguard.core.SkillPrincipal;
import io.github.paveldemyanenko.skillguard.core.SkillRegistry;
import io.github.paveldemyanenko.skillguard.elicitation.DefaultOperationContextSanitizer;
import io.github.paveldemyanenko.skillguard.elicitation.ModernMrtrElicitationHandler;
import io.github.paveldemyanenko.skillguard.metrics.NoOpSkillMetrics;
import io.github.paveldemyanenko.skillguard.policy.NoOpSkillPolicyValidator;
import io.github.paveldemyanenko.skillguard.policy.PolicyMode;
import io.modelcontextprotocol.common.McpTransportContext;
import io.modelcontextprotocol.json.McpJsonDefaults;
import io.modelcontextprotocol.modern.McpSchema.CallToolRequest;
import io.modelcontextprotocol.modern.McpSchema.InputRequiredResult;
import io.modelcontextprotocol.modern.server.HmacRequestStateCodec;
import io.modelcontextprotocol.modern.server.McpRequestContext;
import io.modelcontextprotocol.modern.server.McpRequestContextTestFactory;
import io.modelcontextprotocol.modern.server.feature.McpAsyncToolRepository;
import io.modelcontextprotocol.modern.server.feature.McpChangeFeed;
import org.junit.jupiter.api.Test;
import org.springframework.ai.mcp.modern.InMemoryAsyncResourceRepository;
import org.springframework.ai.mcp.modern.InMemoryAsyncToolRepository;
import org.springframework.core.io.DefaultResourceLoader;
import reactor.test.StepVerifier;

import static org.assertj.core.api.Assertions.assertThat;

class AsyncSkillRepositoriesTest {

	private static final SkillPrincipal PRINCIPAL = new SkillPrincipal("u", "finance", Set.of());

	private final SkillRegistry registry = new SkillRegistry(
			new DefaultSkillResourceLoader(new DefaultResourceLoader(), 131072),
			new DefaultSkillAccessAuthorizer(), new NoOpSkillPolicyValidator(), PolicyMode.OFF);

	private McpRequestContext ctx(String method, String name) {
		return McpRequestContextTestFactory.create(method, name, McpTransportContext.EMPTY);
	}

	private ModernMrtrElicitationHandler handler() {
		var codec = HmacRequestStateCodec.builder().key("0123456789abcdef0123456789abcdef".getBytes()).build();
		return new ModernMrtrElicitationHandler(this.registry, tc -> PRINCIPAL,
				new DefaultOperationContextSanitizer(500), codec, McpJsonDefaults.getMapper(),
				new NoOpSkillMetrics(), new SkillAuditLogger(), null);
	}

	@Test
	void asyncToolRepositoryListsAndFindsSkillTools() {
		this.registry.register(SkillDefinition.builder("sql-guard", "d").instruction("X").build());
		McpAsyncToolRepository delegate = InMemoryAsyncToolRepository.builder().tools(List.of())
				.changeBroadcaster(new McpChangeFeed()).build();
		AsyncSkillToolRepository repository = new AsyncSkillToolRepository(delegate, this.registry, tc -> PRINCIPAL,
				handler(), 500);

		StepVerifier.create(repository.list(ctx("tools/list", null), null))
				.assertNext(page -> assertThat(page.tools())
						.extracting(io.modelcontextprotocol.modern.McpSchema.Tool::name).contains("sql-guard"))
				.verifyComplete();

		StepVerifier.create(repository.find(ctx("tools/call", "sql-guard"), "sql-guard"))
				.assertNext(tool -> assertThat(tool.definition().name()).isEqualTo("sql-guard"))
				.verifyComplete();

		StepVerifier.create(toolCall(repository, "sql-guard")).assertNext(outcome -> {
			assertThat(outcome).isInstanceOf(InputRequiredResult.class);
		}).verifyComplete();
	}

	private reactor.core.publisher.Mono<io.modelcontextprotocol.modern.McpSchema.CallToolOutcome> toolCall(
			AsyncSkillToolRepository repository, String name) {
		return repository.find(ctx("tools/call", name), name)
				.flatMap(tool -> tool.handler().call(ctx("tools/call", name), CallToolRequest.builder(name).build()))
				.map(response -> ((io.modelcontextprotocol.modern.server.McpAsyncResponse.Result<
						? extends io.modelcontextprotocol.modern.McpSchema.CallToolOutcome>) response).result());
	}

	@Test
	void asyncToolRepositoryInvisibleSkillFallsThroughToDelegate() {
		this.registry.register(SkillDefinition.builder("scoped", "d").instruction("X")
				.allowedTenants(Set.of("other")).build());
		McpAsyncToolRepository delegate = InMemoryAsyncToolRepository.builder().tools(List.of())
				.changeBroadcaster(new McpChangeFeed()).build();
		AsyncSkillToolRepository repository = new AsyncSkillToolRepository(delegate, this.registry, tc -> PRINCIPAL,
				handler(), 500);
		StepVerifier.create(repository.list(ctx("tools/list", null), null))
				.assertNext(page -> assertThat(page.tools()).isEmpty()).verifyComplete();
	}

	@Test
	void asyncResourceRepositoryListsAndReadsSkillFiles() {
		this.registry.register(SkillDefinition.builder("cp-skill", "d")
				.instructionLocation("classpath:skills/test-skill/SKILL.md").build());
		var delegate = InMemoryAsyncResourceRepository.builder().resources(List.of()).resourceTemplates(List.of())
				.changeBroadcaster(new McpChangeFeed()).build();
		AsyncSkillResourceRepository repository = new AsyncSkillResourceRepository(delegate,
				new SkillResourceAccess(this.registry), tc -> PRINCIPAL);

		StepVerifier.create(repository.list(ctx("resources/list", null), null))
				.assertNext(page -> assertThat(page.resources())
						.extracting(io.modelcontextprotocol.modern.McpSchema.Resource::uri)
						.contains("skill://cp-skill/SKILL.md"))
				.verifyComplete();

		StepVerifier.create(repository.find(ctx("resources/read", null), "skill://cp-skill/SKILL.md")
				.flatMap(resource -> resource.handler().read(ctx("resources/read", null),
						io.modelcontextprotocol.modern.McpSchema.ReadResourceRequest
								.builder("skill://cp-skill/SKILL.md").build())))
				.assertNext(response -> assertThat(response).isNotNull()).verifyComplete();
	}

	@Test
	void asyncResourceRepositoryUnknownSkillUriRejected() {
		var delegate = InMemoryAsyncResourceRepository.builder().resources(List.of()).resourceTemplates(List.of())
				.changeBroadcaster(new McpChangeFeed()).build();
		AsyncSkillResourceRepository repository = new AsyncSkillResourceRepository(delegate,
				new SkillResourceAccess(this.registry), tc -> PRINCIPAL);
		org.assertj.core.api.Assertions
				.assertThatThrownBy(() -> repository.find(ctx("resources/read", null), "skill://nope/SKILL.md"))
				.isInstanceOf(io.modelcontextprotocol.modern.McpException.class)
				.hasMessageContaining("Unknown resource");
	}
}