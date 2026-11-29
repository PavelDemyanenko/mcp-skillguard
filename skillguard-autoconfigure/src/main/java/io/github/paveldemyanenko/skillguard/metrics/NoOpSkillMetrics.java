package io.github.paveldemyanenko.skillguard.metrics;

import java.time.Duration;

/**
 * No-op реализация при отсутствии Micrometer в classpath.
 */
public class NoOpSkillMetrics implements SkillMetrics {

	@Override
	public void invocation(String skill, String channel, String outcome) {
	}

	@Override
	public void elicitationDuration(String skill, String strategy, String outcome, Duration duration) {
	}

	@Override
	public void overheadDuration(String skill, String channel, Duration duration) {
	}

	@Override
	public void policyValidation(String skill, String decision) {
	}
}