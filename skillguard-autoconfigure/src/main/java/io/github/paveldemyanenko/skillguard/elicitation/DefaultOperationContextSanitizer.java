package io.github.paveldemyanenko.skillguard.elicitation;

import org.jspecify.annotations.Nullable;

/**
 * Default sanitization: removes control (Cc except \n and \t) and invisible
 * format (Cf: zero-width, bidi-override, etc.) characters, trims surrounding whitespace
 * and limits length to {@code max-context-length} (spoofing protection).
 */
public class DefaultOperationContextSanitizer implements OperationContextSanitizer {

	private final int maxLength;

	public DefaultOperationContextSanitizer(int maxLength) {
		if (maxLength < 1) {
			throw new IllegalArgumentException("max-context-length must be positive: " + maxLength);
		}
		this.maxLength = maxLength;
	}

	@Override
	public String sanitize(@Nullable String raw) {
		if (raw == null || raw.isEmpty()) {
			return "";
		}
		StringBuilder cleaned = new StringBuilder(Math.min(raw.length(), this.maxLength));
		raw.codePoints().forEach(codePoint -> {
			if (codePoint == '\n' || codePoint == '\t') {
				cleaned.appendCodePoint(codePoint);
				return;
			}
			int type = Character.getType(codePoint);
			if (type == Character.CONTROL || type == Character.FORMAT || type == Character.SURROGATE
					|| type == Character.UNASSIGNED) {
				return;
			}
			cleaned.appendCodePoint(codePoint);
		});
		String result = cleaned.toString().strip();
		return result.length() <= this.maxLength ? result : result.substring(0, this.maxLength);
	}
}