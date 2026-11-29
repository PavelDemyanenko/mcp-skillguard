package io.github.paveldemyanenko.skillguard.elicitation;

import org.jspecify.annotations.Nullable;

/**
 * SPI for {@code operationContext} sanitization (security).
 */
@FunctionalInterface
public interface OperationContextSanitizer {

	/**
	 * Cleans the operation context of control and invisible Unicode characters and limits length.
	 * @param raw raw value (possibly {@code null})
	 * @return sanitized value, never {@code null}
	 */
	String sanitize(@Nullable String raw);
}