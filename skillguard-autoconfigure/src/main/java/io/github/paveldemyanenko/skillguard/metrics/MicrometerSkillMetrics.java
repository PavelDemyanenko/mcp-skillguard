package io.github.paveldemyanenko.skillguard.metrics;

import java.time.Duration;

import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Timer;

/**
 * Micrometer implementation of starter metrics.
 * Tags are limited to low-cardinality values: skill, channel, strategy, outcome, decision.
 */
public class MicrometerSkillMetrics implements SkillMetrics {

	private final MeterRegistry registry;

	public MicrometerSkillMetrics(MeterRegistry registry) {
		this.registry = registry;
	}

	@Override
	public void invocation(String skill, String channel, String outcome) {
		Counter.builder("mcp.skill.invocations").tag("skill", skill).tag("channel", channel).tag("outcome", outcome)
				.register(this.registry).increment();
	}

	@Override
	public void elicitationDuration(String skill, String strategy, String outcome, Duration duration) {
		Timer.builder("mcp.skill.elicitation.duration").tag("skill", skill).tag("strategy", strategy)
				.tag("outcome", outcome).register(this.registry).record(duration);
	}

	@Override
	public void overheadDuration(String skill, String channel, Duration duration) {
		Timer.builder("mcp.skill.overhead.duration").tag("skill", skill).tag("channel", channel)
				.register(this.registry).record(duration);
	}

	@Override
	public void policyValidation(String skill, String decision) {
		Counter.builder("mcp.skill.policy.validations").tag("skill", skill).tag("decision", decision)
				.register(this.registry).increment();
	}
}