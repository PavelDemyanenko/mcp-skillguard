package io.github.paveldemyanenko.skillguard.core;

import java.security.Principal;
import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.Set;

import io.modelcontextprotocol.common.McpTransportContext;

/**
 * Resolver по умолчанию: читает из transport-контекста ключи {@code principal}
 * ({@link Principal}), {@code tenantId} ({@link String}) и {@code authorities}
 * ({@link Collection} строк).
 *
 * <p>Хостовое приложение должно положить эти значения в контекст через
 * {@code McpTransportContextExtractor} либо переопределить бин {@link SkillPrincipalResolver}.
 * При отсутствии данных возвращается анонимный инициатор.
 */
public class DefaultSkillPrincipalResolver implements SkillPrincipalResolver {

	/** Ключ контекста для {@link Principal}. */
	public static final String PRINCIPAL_KEY = "principal";

	/** Ключ контекста для идентификатора тенанта. */
	public static final String TENANT_ID_KEY = "tenantId";

	/** Ключ контекста для коллекции authorities. */
	public static final String AUTHORITIES_KEY = "authorities";

	@Override
	public SkillPrincipal resolve(McpTransportContext transportContext) {
		Object principalValue = transportContext.get(PRINCIPAL_KEY);
		if (!(principalValue instanceof Principal principal)) {
			return SkillPrincipal.anonymous();
		}
		String tenantId = transportContext.get(TENANT_ID_KEY) instanceof String tenant ? tenant : null;
		Set<String> authorities = new LinkedHashSet<>();
		if (transportContext.get(AUTHORITIES_KEY) instanceof Collection<?> values) {
			for (Object value : values) {
				if (value != null) {
					authorities.add(value.toString());
				}
			}
		}
		return new SkillPrincipal(principal.getName(), tenantId, authorities);
	}
}