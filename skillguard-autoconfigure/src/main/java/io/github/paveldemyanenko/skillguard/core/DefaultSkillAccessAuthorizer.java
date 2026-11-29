package io.github.paveldemyanenko.skillguard.core;

/**
 * Default authorizer: checks {@code allowed-tenants} and {@code required-authorities}
 * from {@link SkillDefinition}.
 *
 * <p><b>Warning:</b> empty restrictions mean access for everyone, including anonymous clients.
 * For production override the {@link SkillAccessAuthorizer} bean with RBAC/ABAC integration
 * (see README, Threat Model section).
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