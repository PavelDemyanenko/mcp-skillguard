package io.github.paveldemyanenko.skillguard.core;

import java.security.Principal;
import java.util.List;
import java.util.Map;

import io.modelcontextprotocol.common.McpTransportContext;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class DefaultSkillPrincipalResolverTest {

	private final DefaultSkillPrincipalResolver resolver = new DefaultSkillPrincipalResolver();

	@Test
	void extractsPrincipalTenantAndAuthorities() {
		Principal principal = () -> "user-1";
		McpTransportContext context = McpTransportContext.create(Map.of(
				DefaultSkillPrincipalResolver.PRINCIPAL_KEY, principal,
				DefaultSkillPrincipalResolver.TENANT_ID_KEY, "finance",
				DefaultSkillPrincipalResolver.AUTHORITIES_KEY, List.of("ROLE_DBA")));
		SkillPrincipal resolved = this.resolver.resolve(context);
		assertThat(resolved.id()).isEqualTo("user-1");
		assertThat(resolved.tenantId()).isEqualTo("finance");
		assertThat(resolved.authorities()).containsExactly("ROLE_DBA");
	}

	@Test
	void anonymousWithoutPrincipal() {
		assertThat(this.resolver.resolve(McpTransportContext.EMPTY)).isEqualTo(SkillPrincipal.anonymous());
	}

	@Test
	void missingOptionalAttributes() {
		McpTransportContext context = McpTransportContext
				.create(Map.of(DefaultSkillPrincipalResolver.PRINCIPAL_KEY, (Principal) () -> "u"));
		SkillPrincipal resolved = this.resolver.resolve(context);
		assertThat(resolved.id()).isEqualTo("u");
		assertThat(resolved.tenantId()).isNull();
		assertThat(resolved.authorities()).isEmpty();
	}
}