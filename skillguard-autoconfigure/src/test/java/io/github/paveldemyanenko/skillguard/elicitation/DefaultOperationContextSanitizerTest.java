package io.github.paveldemyanenko.skillguard.elicitation;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class DefaultOperationContextSanitizerTest {

	private final DefaultOperationContextSanitizer sanitizer = new DefaultOperationContextSanitizer(500);

	@Test
	void nullAndEmptyBecomeEmptyString() {
		assertThat(this.sanitizer.sanitize(null)).isEmpty();
		assertThat(this.sanitizer.sanitize("")).isEmpty();
	}

	@Test
	void controlCharactersRemoved() {
		assertThat(this.sanitizer.sanitize("drop\u0000 table\u0007;")).isEqualTo("drop table;");
	}

	@Test
	void newlineAndTabPreserved() {
		assertThat(this.sanitizer.sanitize("line1\nline2\tend")).isEqualTo("line1\nline2\tend");
	}

	@Test
	void invisibleUnicodeRemoved() {
		String spoofed = "pay\u200Bment\u202E\u2066check";
		assertThat(this.sanitizer.sanitize(spoofed)).isEqualTo("paymentcheck");
	}

	@Test
	void truncatedToMaxLength() {
		DefaultOperationContextSanitizer limited = new DefaultOperationContextSanitizer(10);
		assertThat(limited.sanitize("a".repeat(50))).hasSize(10);
	}

	@Test
	void surroundingWhitespaceStripped() {
		assertThat(this.sanitizer.sanitize("  context  ")).isEqualTo("context");
	}
}