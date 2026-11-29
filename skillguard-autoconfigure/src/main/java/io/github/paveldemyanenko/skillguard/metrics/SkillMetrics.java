package io.github.paveldemyanenko.skillguard.metrics;

import java.time.Duration;

/**
 * SPI метрик стартера.
 *
 * <p>Ограничение кардинальности: запрещено добавлять в теги traceId, correlationId,
 * principalId, sessionId и пользовательские аргументы.
 */
public interface SkillMetrics {

	/** Вызов/чтение скилла: {@code mcp.skill.invocations} (Counter). */
	void invocation(String skill, String channel, String outcome);

	/** Длительность Elicitation: {@code mcp.skill.elicitation.duration} (Timer). */
	void elicitationDuration(String skill, String strategy, String outcome, Duration duration);

	/** Overhead стартера без ожидания пользователя: {@code mcp.skill.overhead.duration} (Timer). */
	void overheadDuration(String skill, String channel, Duration duration);

	/** Policy-валидация: {@code mcp.skill.policy.validations} (Counter). */
	void policyValidation(String skill, String decision);
}