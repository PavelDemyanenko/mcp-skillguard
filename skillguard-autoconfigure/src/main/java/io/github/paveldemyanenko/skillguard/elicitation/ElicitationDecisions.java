package io.github.paveldemyanenko.skillguard.elicitation;

import java.security.MessageDigest;
import java.nio.charset.StandardCharsets;
import java.util.Map;

import io.github.paveldemyanenko.skillguard.core.SkillDefinition;
import org.jspecify.annotations.Nullable;

/**
 * Общая логика принятия решения по ответу Elicitation (, fail-closed).
 * Используется Modern- и Legacy-обработчиками.
 */
public final class ElicitationDecisions {

	private ElicitationDecisions() {
	}

	/**
	 * Вычисляет исход для form-стратегий.
	 * @param action имя Action (ACCEPT / DECLINE / CANCEL)
	 * @param content поля ответа формы (не логируются)
	 * @param definition модель скилла
	 * @param expectedChallengeHash SHA-256 ожидаемого challenge-токена (CHALLENGE_TEXT_FORM)
	 * @return исход подтверждения
	 */
	public static ElicitationOutcome decide(String action, @Nullable Map<String, Object> content,
			SkillDefinition definition, @Nullable String expectedChallengeHash) {
		if ("DECLINE".equals(action)) {
			return ElicitationOutcome.DECLINED;
		}
		if ("CANCEL".equals(action)) {
			return ElicitationOutcome.CANCELLED;
		}
		if (!"ACCEPT".equals(action)) {
			return ElicitationOutcome.CANCELLED;
		}
		Map<String, Object> fields = content == null ? Map.of() : content;
		return switch (definition.elicitationStrategy()) {
			case BOOLEAN_FORM -> Boolean.TRUE.equals(fields.get("confirmed")) ? ElicitationOutcome.ACCEPTED
					: ElicitationOutcome.CONFIRMED_FALSE;
			case CHALLENGE_TEXT_FORM -> {
				Object submitted = fields.get(definition.challengeFieldName());
				if (!(submitted instanceof String value) || expectedChallengeHash == null) {
					yield ElicitationOutcome.CHALLENGE_MISMATCH;
				}
				String submittedHash = io.github.paveldemyanenko.skillguard.audit.SkillAuditLogger.sha256(value);
				yield constantTimeEquals(submittedHash, expectedChallengeHash) ? ElicitationOutcome.ACCEPTED
						: ElicitationOutcome.CHALLENGE_MISMATCH;
			}
			case URL_REDIRECT -> ElicitationOutcome.CANCELLED;
		};
	}

	/** Сравнение в постоянном времени. */
	public static boolean constantTimeEquals(String a, String b) {
		return MessageDigest.isEqual(a.getBytes(StandardCharsets.UTF_8), b.getBytes(StandardCharsets.UTF_8));
	}
}