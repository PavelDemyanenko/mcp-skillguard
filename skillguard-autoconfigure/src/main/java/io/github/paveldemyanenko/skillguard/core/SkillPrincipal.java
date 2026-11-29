package io.github.paveldemyanenko.skillguard.core;

import java.util.Set;

import org.jspecify.annotations.Nullable;

/**
 * Authenticated MCP request initiator used for tenant/identity filtering of skills.
 *
 * @param id user identifier (principalId); {@code null} for anonymous requests
 * @param tenantId tenant identifier; {@code null} when undefined
 * @param authoritiesGranted user authorities (e.g. Spring Security roles)
 */
public record SkillPrincipal(@Nullable String id, @Nullable String tenantId, Set<String> authorities) {

	public SkillPrincipal {
		authorities = authorities == null ? Set.of() : Set.copyOf(authorities);
	}

	/** Anonymous (unauthenticated) initiator. */
	public static SkillPrincipal anonymous() {
		return new SkillPrincipal(null, null, Set.of());
	}
}