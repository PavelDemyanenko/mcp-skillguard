package io.github.paveldemyanenko.skillguard.autoconfigure;

import java.util.List;

import io.github.paveldemyanenko.skillguard.core.SkillAccessAuthorizer;
import io.github.paveldemyanenko.skillguard.core.SkillRegistry;
import io.github.paveldemyanenko.skillguard.metrics.MicrometerSkillMetrics;
import io.github.paveldemyanenko.skillguard.metrics.NoOpSkillMetrics;
import io.github.paveldemyanenko.skillguard.metrics.SkillMetrics;
import io.github.paveldemyanenko.skillguard.policy.NoOpSkillPolicyValidator;
import io.github.paveldemyanenko.skillguard.policy.PolicyVerdict;
import io.github.paveldemyanenko.skillguard.policy.SkillPolicyValidator;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import static org.assertj.core.api.Assertions.assertThat;

class SkillStarterAutoConfigurationTest {

	private final ApplicationContextRunner runner = new ApplicationContextRunner()
			.withConfiguration(AutoConfigurations.of(
					org.springframework.boot.validation.autoconfigure.ValidationAutoConfiguration.class,
					SkillStarterAutoConfiguration.class));

	@Test
	void activatesByDefaultWithMcpOnClasspath() {
		this.runner.run(context -> assertThat(context).hasSingleBean(SkillRegistry.class));
	}

	@Test
	void disabledByProperty() {
		this.runner.withPropertyValues("mcp.skill.enabled=false")
				.run(context -> assertThat(context).doesNotHaveBean(SkillRegistry.class));
	}

	@Test
	void registersConfiguredSkills() {
		this.runner.withPropertyValues("mcp.skill.skills[0].name=demo", "mcp.skill.skills[0].description=d",
				"mcp.skill.skills[0].instruction=body")
				.run(context -> assertThat(context.getBean(SkillRegistry.class).findAll()).hasSize(1));
	}

	@Test
	void duplicateNamesFailFast() {
		this.runner.withPropertyValues("mcp.skill.skills[0].name=dup", "mcp.skill.skills[0].description=d",
				"mcp.skill.skills[0].instruction=body", "mcp.skill.skills[1].name=dup",
				"mcp.skill.skills[1].description=d", "mcp.skill.skills[1].instruction=body")
				.run(context -> assertThat(context).hasFailed());
	}

	@Test
	void invalidInstructionSourceFailsFast() {
		this.runner.withPropertyValues("mcp.skill.skills[0].name=bad", "mcp.skill.skills[0].description=d")
				.run(context -> assertThat(context).hasFailed());
	}

	@Test
	void policyEnforceBlocksAtStartup() {
		this.runner.withUserConfiguration(BlockingPolicyConfiguration.class)
				.withPropertyValues("mcp.skill.skills[0].name=bad", "mcp.skill.skills[0].description=d",
						"mcp.skill.skills[0].instruction=body")
				.run(context -> assertThat(context).hasFailed());
	}

	@Test
	void customAuthorizerTakesPrecedence() {
		this.runner.withUserConfiguration(CustomAuthorizerConfiguration.class)
				.run(context -> assertThat(context.getBean(SkillAccessAuthorizer.class))
						.isSameAs(CustomAuthorizerConfiguration.AUTHORIZER));
	}

	@Test
	void noOpMetricsWithoutMicrometerRegistry() {
		this.runner.run(context -> assertThat(context.getBean(SkillMetrics.class)).isInstanceOf(NoOpSkillMetrics.class));
	}

	@Test
	void micrometerMetricsWhenRegistryPresent() {
		this.runner.withBean(SimpleMeterRegistry.class)
				.run(context -> assertThat(context.getBean(SkillMetrics.class))
						.isInstanceOf(MicrometerSkillMetrics.class));
	}

	@Configuration(proxyBeanMethods = false)
	static class BlockingPolicyConfiguration {

		@Bean
		SkillPolicyValidator blockingValidator() {
			return (definition, text) -> PolicyVerdict.violation("blocked");
		}
	}

	@Configuration(proxyBeanMethods = false)
	static class CustomAuthorizerConfiguration {

		static final SkillAccessAuthorizer AUTHORIZER = (definition, principal) -> false;

		@Bean
		SkillAccessAuthorizer customAuthorizer() {
			return AUTHORIZER;
		}
	}
}