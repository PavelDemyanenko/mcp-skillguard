package io.github.paveldemyanenko.skillguard.core;

/**
 * Authorizer по умолчанию: проверяет {@code allowed-tenants} и {@code required-authorities}
 * из {@link SkillDefinition}.
 *
 * <p><b>Внимание:</b> пустые ограничения означают доступ для всех, включая анонимных клиентов.
 * Для продакшена переопределите бин {@link SkillAccessAuthorizer} интеграцией с RBAC/ABAC
 * (см. README, раздел Threat Model).
 */
public class DefaultSkillAccessAuthorizer implements SkillAccessAuthorizer {

	@Override
	public boolean isVisible(SkillDefinition definition, SkillPrincipal principal) {
		if (!definition.allowedTenants().isEmpty()
				&& (principal.tenantId() == null || !definition.allowedTenants().contains(principal.tenantId()))) {
			return false;
		}
		return definition.requiredAuthorities().isEmpty()
				|| principal.authorities().containsAll(definition.requiredAuthorities());
	}
}