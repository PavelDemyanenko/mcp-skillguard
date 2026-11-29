package io.github.paveldemyanenko.skillguard.core;

/**
 * Skill loading error (fail-fast at startup).
 */
public class SkillLoadException extends RuntimeException {

	public SkillLoadException(String message) {
		super(message);
	}

	public SkillLoadException(String message, Throwable cause) {
		super(message, cause);
	}
}