package io.github.paveldemyanenko.skillguard.autoconfigure;

import org.springframework.context.annotation.Condition;
import org.springframework.context.annotation.ConditionContext;
import org.springframework.core.type.AnnotatedTypeMetadata;

/**
 * Condition for fallback publication: HYBRID (default) or TOOL_FALLBACK_ONLY.
 */
public class ToolFallbackCondition implements Condition {

	@Override
	public boolean matches(ConditionContext context, AnnotatedTypeMetadata metadata) {
		String mode = context.getEnvironment().getProperty("mcp.skill.publication-mode", "HYBRID");
		return "HYBRID".equalsIgnoreCase(mode) || "TOOL_FALLBACK_ONLY".equalsIgnoreCase(mode);
	}
}