package io.github.paveldemyanenko.skillguard.elicitation;

import org.jspecify.annotations.Nullable;

/**
 * SPI санитизации {@code operationContext} (Безопасность).
 */
@FunctionalInterface
public interface OperationContextSanitizer {

	/**
	 * Очищает контекст операции от управляющих и невидимых Unicode-символов и ограничивает длину.
	 * @param raw исходное значение (возможно {@code null})
	 * @return санитизированное значение, никогда {@code null}
	 */
	String sanitize(@Nullable String raw);
}