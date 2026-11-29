package io.github.paveldemyanenko.skillguard.elicitation;

/**
 * Политика при отсутствии поддержки Elicitation клиентом (Legacy).
 */
public enum UnsupportedElicitationPolicy {

	/** Отказать в выдаче инструкции (fail-closed). */
	FAIL,

	/** Выдать инструкцию без подтверждения, молча. */
	SKIP,

	/** Выдать инструкцию без подтверждения с предупреждением в аудит. */
	WARN
}