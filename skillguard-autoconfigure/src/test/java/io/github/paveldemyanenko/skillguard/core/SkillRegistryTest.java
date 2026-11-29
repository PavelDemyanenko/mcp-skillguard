package io.github.paveldemyanenko.skillguard.core;

import java.util.List;
import java.util.Set;
import java.util.concurrent.atomic.AtomicInteger;

import io.github.paveldemyanenko.skillguard.policy.NoOpSkillPolicyValidator;
import io.github.paveldemyanenko.skillguard.policy.PolicyMode;
import io.github.paveldemyanenko.skillguard.policy.PolicyVerdict;
import io.github.paveldemyanenko.skillguard.policy.SkillPolicyValidator;
import io.github.paveldemyanenko.skillguard.policy.SkillPolicyViolationException;
import org.junit.jupiter.api.Test;
import org.springframework.core.io.DefaultResourceLoader;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class SkillRegistryTest {

	private final SkillResourceLoader loader = new DefaultSkillResourceLoader(new DefaultResourceLoader(), 131072);

	private SkillRegistry registry(PolicyMode mode, SkillPolicyValidator validator) {
		return new SkillRegistry(this.loader, new DefaultSkillAccessAuthorizer(), validator, mode);
	}

	private static SkillDefinition skill(String name, Set<String> tenants) {
		return SkillDefinition.builder(name, "desc").instruction("body").allowedTenants(tenants).build();
	}

	@Test
	void registerAndFindAll() {
		SkillRegistry registry = registry(PolicyMode.OFF, new NoOpSkillPolicyValidator());
		registry.register(skill("a", Set.of()));
		assertThat(registry.findAll()).extracting(SkillDefinition::name).containsExactly("a");
	}

	@Test
	void duplicateNameRejected() {
		SkillRegistry registry = registry(PolicyMode.OFF, new NoOpSkillPolicyValidator());
		registry.register(skill("a", Set.of()));
		assertThatThrownBy(() -> registry.register(skill("a", Set.of())))
				.isInstanceOf(IllegalArgumentException.class).hasMessageContaining("Duplicate");
	}

	@Test
	void tenantFilteringOnAllReadPoints() {
		SkillRegistry registry = registry(PolicyMode.OFF, new NoOpSkillPolicyValidator());
		registry.register(skill("finance-skill", Set.of("finance")));
		SkillPrincipal finance = new SkillPrincipal("u1", "finance", Set.of());
		SkillPrincipal other = new SkillPrincipal("u2", "retail", Set.of());

		assertThat(registry.findVisibleFor(finance)).extracting(SkillDefinition::name)
				.containsExactly("finance-skill");
		assertThat(registry.findVisibleFor(other)).isEmpty();
		assertThat(registry.getVisible("finance-skill", finance)).isPresent();
		assertThat(registry.getVisible("finance-skill", other)).isEmpty();
	}

	@Test
	void denialDoesNotRevealExistence() {
		SkillRegistry registry = registry(PolicyMode.OFF, new NoOpSkillPolicyValidator());
		registry.register(skill("secret", Set.of("finance")));
		SkillPrincipal outsider = new SkillPrincipal("u", "retail", Set.of());
		assertThat(registry.getVisible("secret", outsider)).isEqualTo(registry.getVisible("nonexistent", outsider));
	}

	@Test
	void anonymousDeniedForTenantScopedSkill() {
		SkillRegistry registry = registry(PolicyMode.OFF, new NoOpSkillPolicyValidator());
		registry.register(skill("scoped", Set.of("finance")));
		assertThat(registry.findVisibleFor(SkillPrincipal.anonymous())).isEmpty();
	}

	@Test
	void enforceBlocksViolatingSkill() {
		SkillPolicyValidator blocking = (definition, text) -> PolicyVerdict.violation("hidden shell command");
		SkillRegistry registry = registry(PolicyMode.ENFORCE, blocking);
		assertThatThrownBy(() -> registry.register(skill("bad", Set.of())))
				.isInstanceOf(SkillPolicyViolationException.class);
		assertThat(registry.findAll()).isEmpty();
	}

	@Test
	void auditOnlyPublishesWithWarning() {
		SkillPolicyValidator flagging = (definition, text) -> PolicyVerdict.violation("suspicious pattern");
		SkillRegistry registry = registry(PolicyMode.AUDIT_ONLY, flagging);
		registry.register(skill("flagged", Set.of()));
		assertThat(registry.findAll()).hasSize(1);
	}

	@Test
	void offSkipsValidation() {
		AtomicInteger calls = new AtomicInteger();
		SkillPolicyValidator counting = (definition, text) -> {
			calls.incrementAndGet();
			return PolicyVerdict.allow();
		};
		SkillRegistry registry = registry(PolicyMode.OFF, counting);
		registry.register(skill("a", Set.of()));
		assertThat(calls).hasValue(0);
	}

	@Test
	void changeListenersNotified() {
		SkillRegistry registry = registry(PolicyMode.OFF, new NoOpSkillPolicyValidator());
		AtomicInteger changes = new AtomicInteger();
		registry.addChangeListener(changes::incrementAndGet);
		registry.register(skill("a", Set.of()));
		registry.unregister("a");
		registry.unregister("a");
		assertThat(changes).hasValue(2);
	}

	@Test
	void authoritiesFiltering() {
		SkillRegistry registry = registry(PolicyMode.OFF, new NoOpSkillPolicyValidator());
		registry.register(SkillDefinition.builder("dba", "d").instruction("x")
				.requiredAuthorities(Set.of("ROLE_DBA")).build());
		assertThat(registry.findVisibleFor(new SkillPrincipal("u", null, Set.of("ROLE_DBA")))).hasSize(1);
		assertThat(registry.findVisibleFor(new SkillPrincipal("u", null, Set.of("ROLE_DEV")))).isEmpty();
	}

	@Test
	void visibleLoadedSkillCarriesManifest() {
		SkillRegistry registry = registry(PolicyMode.OFF, new NoOpSkillPolicyValidator());
		registry.register(SkillDefinition.builder("cp", "d")
				.instructionLocation("classpath:skills/test-skill/SKILL.md").build());
		LoadedSkill loaded = registry.getVisible("cp", SkillPrincipal.anonymous()).orElseThrow();
		assertThat(loaded.manifest().files()).isNotEmpty();
		assertThat(loaded.manifest().files().get(0).sha256()).hasSize(64);
	}
}