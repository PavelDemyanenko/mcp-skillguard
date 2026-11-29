package io.github.paveldemyanenko.skillguard.core;

import java.util.Set;

import org.jspecify.annotations.Nullable;

/**
 * Аутентифицированный инициатор MCP-запроса, используемый для tenant/identity-фильтрации скиллов.
 *
 * @param id идентификатор пользователя (principalId); {@code null} для анонимного запроса
 * @param tenantId идентификатор тенанта; {@code null}, если тенант не определён
 * @param authoritiesGranted authorities пользователя (например, роли Spring Security)
 */
public record SkillPrincipal(@Nullable String id, @Nullable String tenantId, Set<String> authorities) {

	public SkillPrincipal {
		authorities = authorities == null ? Set.of() : Set.copyOf(authorities);
	}

	/** Анонимный (неаутентифицированный) инициатор. */
	public static SkillPrincipal anonymous() {
		return new SkillPrincipal(null, null, Set.of());
	}
}