package io.github.paveldemyanenko.skillguard.policy;

/**
 * Режим policy-валидации скиллов.
 */
public enum PolicyMode {

	/** Валидация отключена. */
	OFF,

	/** Нарушения помечаются предупреждением, скилл публикуется. */
	AUDIT_ONLY,

	/** Нарушения блокируют публикацию (fail-closed). */
	ENFORCE
}