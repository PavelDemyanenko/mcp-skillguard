package io.github.paveldemyanenko.skillguard.metrics;

import java.time.Duration;

/**
 * SPI for starter metrics.
 *
 * <p>Cardinality constraint: never add traceId, correlationId,
 * principalId, sessionId or user arguments to tags.
 */
public interface SkillMetrics {

	/** Skill invocation/read: {@code mcp.skill.invocations} (Counter). */
	void invocation(String skill, String channel, String outcome);

	/** Elicitation duration: {@code mcp.skill.elicitation.duration} (Timer). */
	void elicitationDuration(String skill, String strategy, String outcome, Duration duration);

	/** Starter overhead excluding user wait: {@code mcp.skill.overhead.duration} (Timer). */
	void overheadDuration(String skill, String channel, Duration duration);

	/** Policy validation: {@code mcp.skill.policy.validations} (Counter). */
	void policyValidation(String skill, String decision);
}