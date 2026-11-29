package io.github.paveldemyanenko.skillguard.policy;

/**
 * Результат policy-проверки скилла.
 *
 * @param compliant {@code true}, если нарушений не обнаружено
 * @param reason описание нарушения для аудита; не должен содержать текст инструкции или секреты
 */
public record PolicyVerdict(boolean compliant, String reason) {

	private static final PolicyVerdict COMPLIANT = new PolicyVerdict(true, "");

	/** Проверка пройдена. */
	public static PolicyVerdict allow() {
		return COMPLIANT;
	}

	/** Обнаружено нарушение. */
	public static PolicyVerdict violation(String reason) {
		return new PolicyVerdict(false, reason);
	}
}