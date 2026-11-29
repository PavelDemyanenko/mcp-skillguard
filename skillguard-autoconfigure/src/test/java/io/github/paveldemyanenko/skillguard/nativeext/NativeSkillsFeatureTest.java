package io.github.paveldemyanenko.skillguard.nativeext;

import java.util.Map;
import java.util.Set;

import io.github.paveldemyanenko.skillguard.core.DefaultSkillAccessAuthorizer;
import io.github.paveldemyanenko.skillguard.core.DefaultSkillResourceLoader;
import io.github.paveldemyanenko.skillguard.core.SkillDefinition;
import io.github.paveldemyanenko.skillguard.core.SkillPrincipal;
import io.github.paveldemyanenko.skillguard.core.SkillRegistry;
import io.github.paveldemyanenko.skillguard.policy.NoOpSkillPolicyValidator;
import io.github.paveldemyanenko.skillguard.policy.PolicyMode;
import io.modelcontextprotocol.common.McpTransportContext;
import io.modelcontextprotocol.json.McpJsonDefaults;
import io.modelcontextprotocol.modern.McpException;
import io.modelcontextprotocol.modern.server.McpAsyncResponse;
import io.modelcontextprotocol.modern.server.McpRequestContext;
import io.modelcontextprotocol.modern.server.McpRequestContextTestFactory;
import org.junit.jupiter.api.Test;
import org.springframework.core.io.DefaultResourceLoader;
import reactor.core.publisher.Mono;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class NativeSkillsFeatureTest {

	private static final SkillPrincipal FINANCE = new SkillPrincipal("u1", "finance", Set.of());

	private final SkillRegistry registry = new SkillRegistry(
			new DefaultSkillResourceLoader(new DefaultResourceLoader(), 131072),
			new DefaultSkillAccessAuthorizer(), new NoOpSkillPolicyValidator(), PolicyMode.OFF);

	private NativeSkillsFeature feature(SkillPrincipal principal) {
		return new NativeSkillsFeature(this.registry, tc -> principal, McpJsonDefaults.getMapper());
	}

	private McpRequestContext ctx(String method) {
		return McpRequestContextTestFactory.create(method, null, McpTransportContext.EMPTY);
	}

	@SuppressWarnings("unchecked")
	private static <T> T result(Mono<? extends McpAsyncResponse<?>> mono) {
		McpAsyncResponse<?> response = mono.block();
		assertThat(response).isInstanceOf(McpAsyncResponse.Result.class);
		return (T) ((McpAsyncResponse.Result<?>) response).result();
	}

	@Test
	void listFiltersByTenant() {
		this.registry.register(SkillDefinition.builder("finance-skill", "d").instruction("x")
				.allowedTenants(Set.of("finance")).build());
		this.registry.register(SkillDefinition.builder("public-skill", "d").instruction("x").build());

		NativeSkillsFeature.SkillsListResult finance = result(feature(FINANCE).handle(ctx("skills/list"), Map.of()));
		assertThat(finance.skills()).extracting(NativeSkillsFeature.SkillSummary::name)
				.containsExactlyInAnyOrder("finance-skill", "public-skill");

		NativeSkillsFeature.SkillsListResult retail = result(
				feature(new SkillPrincipal("u2", "retail", Set.of())).handle(ctx("skills/list"), Map.of()));
		assertThat(retail.skills()).extracting(NativeSkillsFeature.SkillSummary::name)
				.containsExactly("public-skill");
	}

	@Test
	void getReturnsInstructionAndManifest() {
		this.registry.register(SkillDefinition.builder("cp-skill", "d")
				.instructionLocation("classpath:skills/test-skill/SKILL.md").build());
		NativeSkillsFeature.SkillGetResult result = result(
				feature(FINANCE).handle(ctx("skills/get"), Map.of("name", "cp-skill")));
		assertThat(result.instruction()).contains("Instruction body");
		assertThat(result.files()).isNotEmpty();
		assertThat(result.files().get(0).sha256()).hasSize(64);
		assertThat(result.files().get(0).sizeBytes()).isPositive();
	}

	@Test
	void getUnknownOrInvisibleSkillFailsWithoutLeakingExistence() {
		this.registry.register(SkillDefinition.builder("scoped", "d").instruction("x")
				.allowedTenants(Set.of("finance")).build());
		NativeSkillsFeature retail = feature(new SkillPrincipal("u2", "retail", Set.of()));
		assertThatThrownBy(() -> retail.handle(ctx("skills/get"), Map.of("name", "scoped")).block())
				.isInstanceOf(McpException.class).hasMessageContaining("Unknown skill");
		assertThatThrownBy(() -> retail.handle(ctx("skills/get"), Map.of("name", "nonexistent")).block())
				.isInstanceOf(McpException.class).hasMessageContaining("Unknown skill");
	}

	@Test
	void extensionDeclaredInCapabilities() {
		io.modelcontextprotocol.modern.McpSchema.ServerCapabilities.Builder builder =
				io.modelcontextprotocol.modern.McpSchema.ServerCapabilities.builder();
		feature(FINANCE).capabilities(builder);
		assertThat(builder.build().extensions()).containsKey(NativeSkillsFeature.EXTENSION_ID);
	}
}