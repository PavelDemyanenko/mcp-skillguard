package io.github.paveldemyanenko.skillguard.nativeext;

import java.util.Set;

import io.github.paveldemyanenko.skillguard.core.DefaultSkillAccessAuthorizer;
import io.github.paveldemyanenko.skillguard.core.DefaultSkillResourceLoader;
import io.github.paveldemyanenko.skillguard.core.SkillDefinition;
import io.github.paveldemyanenko.skillguard.core.SkillPrincipal;
import io.github.paveldemyanenko.skillguard.core.SkillRegistry;
import io.github.paveldemyanenko.skillguard.policy.NoOpSkillPolicyValidator;
import io.github.paveldemyanenko.skillguard.policy.PolicyMode;
import io.modelcontextprotocol.modern.McpException;
import org.junit.jupiter.api.Test;
import org.springframework.core.io.DefaultResourceLoader;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class SkillResourceAccessTest {

	private final SkillRegistry registry = new SkillRegistry(
			new DefaultSkillResourceLoader(new DefaultResourceLoader(), 131072),
			new DefaultSkillAccessAuthorizer(), new NoOpSkillPolicyValidator(), PolicyMode.OFF);

	private final SkillResourceAccess access = new SkillResourceAccess(this.registry);

	private static final SkillPrincipal PRINCIPAL = new SkillPrincipal("u", null, Set.of());

	@Test
	void nonSkillUriReturnsEmpty() {
		assertThat(this.access.read("https://other/resource", PRINCIPAL)).isEmpty();
		assertThat(SkillResourceAccess.isSkillUri("https://x")).isFalse();
	}

	@Test
	void malformedSkillUrisReturnEmpty() {
		assertThat(this.access.read("skill://noslash", PRINCIPAL)).isEmpty();
		assertThat(this.access.read("skill://name/", PRINCIPAL)).isEmpty();
		assertThat(this.access.read("skill:///path", PRINCIPAL)).isEmpty();
	}

	@Test
	void unknownReferencePathRejected() {
		this.registry.register(SkillDefinition.builder("s", "d").instruction("x").build());
		assertThatThrownBy(() -> this.access.read("skill://s/references/nope.md", PRINCIPAL))
				.isInstanceOf(McpException.class);
	}

	@Test
	void invisibleSkillReturnsEmpty() {
		this.registry.register(SkillDefinition.builder("s", "d").instruction("x")
				.allowedTenants(Set.of("other")).build());
		assertThat(this.access.read("skill://s/SKILL.md", PRINCIPAL)).isEmpty();
		assertThat(this.access.visibleResources(PRINCIPAL)).isEmpty();
	}

	@Test
	void referenceContentReadable() {
		this.registry.register(SkillDefinition.builder("s", "d")
				.instructionLocation("classpath:skills/test-skill/SKILL.md")
				.references(java.util.List.of("classpath:skills/test-skill/references/checklist.md")).build());
		assertThat(this.access.read("skill://s/references/checklist.md", PRINCIPAL))
				.hasValueSatisfying(text -> assertThat(text).contains("Checklist"));
		assertThat(this.access.visibleResources(PRINCIPAL)).hasSize(2);
	}
}