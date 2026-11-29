package io.github.paveldemyanenko.skillguard.core;

import io.modelcontextprotocol.common.McpTransportContext;

/**
 * SPI for extracting {@link SkillPrincipal} from the MCP request transport context.
 *
 * <p>The host application may define a {@code McpTransportContextExtractor} bean putting
 * authentication data into the context, or override this resolver directly
 * (Spring Security / corporate SSO integration).
 */
@FunctionalInterface
public interface SkillPrincipalResolver {

	/**
	 * Extracts the request initiator from the transport context.
	 * @param transportContext MCP transport context
	 * @return initiator; {@link SkillPrincipal#anonymous()} when unauthenticated
	 */
	SkillPrincipal resolve(McpTransportContext transportContext);
}