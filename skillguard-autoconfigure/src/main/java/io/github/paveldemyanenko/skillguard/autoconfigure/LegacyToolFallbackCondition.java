package io.github.paveldemyanenko.skillguard.autoconfigure;

import org.springframework.context.annotation.Condition;
import org.springframework.context.annotation.ConditionContext;
import org.springframework.core.type.AnnotatedTypeMetadata;

/**
 * Condition for Legacy fallback publication: protocol SSE/STREAMABLE (default STREAMABLE)
 * and publication mode HYBRID (default) or TOOL_FALLBACK_ONLY.
 */
public class LegacyToolFallbackCondition implements Condition {

	@Override
	public boolean matches(ConditionContext context, AnnotatedTypeMetadata metadata) {
		String protocol = context.getEnvironment().getProperty("spring.ai.mcp.server.protocol", "STREAMABLE");
		boolean legacyProtocol = "SSE".equalsIgnoreCase(protocol) || "STREAMABLE".equalsIgnoreCase(protocol);
		String mode = context.getEnvironment().getProperty("mcp.skill.publication-mode", "HYBRID");
		boolean fallback = "HYBRID".equalsIgnoreCase(mode) || "TOOL_FALLBACK_ONLY".equalsIgnoreCase(mode);
		return legacyProtocol && fallback;
	}
}