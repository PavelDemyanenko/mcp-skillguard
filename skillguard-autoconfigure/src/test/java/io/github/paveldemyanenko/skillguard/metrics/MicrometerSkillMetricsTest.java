package io.github.paveldemyanenko.skillguard.metrics;

import java.time.Duration;

import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class MicrometerSkillMetricsTest {

	private final SimpleMeterRegistry registry = new SimpleMeterRegistry();

	private final MicrometerSkillMetrics metrics = new MicrometerSkillMetrics(this.registry);

	@Test
	void invocationCounter() {
		this.metrics.invocation("s", "TOOL_FALLBACK", "ACCEPTED");
		assertThat(this.registry.get("mcp.skill.invocations").tag("skill", "s").tag("channel", "TOOL_FALLBACK")
				.tag("outcome", "ACCEPTED").counter().count()).isEqualTo(1);
	}

	@Test
	void elicitationTimer() {
		this.metrics.elicitationDuration("s", "BOOLEAN_FORM", "ACCEPTED", Duration.ofMillis(42));
		assertThat(this.registry.get("mcp.skill.elicitation.duration").tag("strategy", "BOOLEAN_FORM").timer().count())
				.isEqualTo(1);
	}

	@Test
	void overheadTimer() {
		this.metrics.overheadDuration("s", "NATIVE_SKILLS", Duration.ofMillis(1));
		assertThat(this.registry.get("mcp.skill.overhead.duration").tag("channel", "NATIVE_SKILLS").timer().count())
				.isEqualTo(1);
	}

	@Test
	void policyCounter() {
		this.metrics.policyValidation("s", "ALLOW");
		assertThat(this.registry.get("mcp.skill.policy.validations").tag("decision", "ALLOW").counter().count())
				.isEqualTo(1);
	}
}