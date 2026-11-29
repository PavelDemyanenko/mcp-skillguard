package io.github.paveldemyanenko.skillguard.core;

/**
 * Ошибка загрузки скилла (fail-fast при старте).
 */
public class SkillLoadException extends RuntimeException {

	public SkillLoadException(String message) {
		super(message);
	}

	public SkillLoadException(String message, Throwable cause) {
		super(message, cause);
	}
}