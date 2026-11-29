package io.github.paveldemyanenko.skillguard.autoconfigure;

import org.springframework.context.annotation.Condition;
import org.springframework.context.annotation.ConditionContext;
import org.springframework.core.type.AnnotatedTypeMetadata;

/**
 * Условие нативной публикации: HYBRID (по умолчанию) или NATIVE_ONLY.
 */
public class NativePublicationCondition implements Condition {

	@Override
	public boolean matches(ConditionContext context, AnnotatedTypeMetadata metadata) {
		String mode = context.getEnvironment().getProperty("mcp.skill.publication-mode", "HYBRID");
		return "HYBRID".equalsIgnoreCase(mode) || "NATIVE_ONLY".equalsIgnoreCase(mode);
	}
}