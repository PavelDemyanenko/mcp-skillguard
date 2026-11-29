package io.github.paveldemyanenko.skillguard.core;

import java.security.Principal;
import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.Set;

import io.modelcontextprotocol.common.McpTransportContext;

/**
 * Default resolver: reads the {@code principal} key ({@link Principal}),
 * {@code tenantId} ({@link String}) and {@code authorities}
 * ({@link Collection} of strings) from the transport context.
 *
 * <p>The host application must put these values into the context via
 * {@code McpTransportContextExtractor} or override the {@link SkillPrincipalResolver} bean.
 * Returns an anonymous initiator when data is absent.
 */
public class DefaultSkillPrincipalResolver implements SkillPrincipalResolver {

	/** Context key for {@link Principal}. */
	public static final String PRINCIPAL_KEY = "principal";

	/** Context key for the tenant identifier. */
	public static final String TENANT_ID_KEY = "tenantId";

	/** Context key for the authorities collection. */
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