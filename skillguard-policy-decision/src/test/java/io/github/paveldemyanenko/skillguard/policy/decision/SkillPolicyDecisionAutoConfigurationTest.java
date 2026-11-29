package io.github.paveldemyanenko.skillguard.policy.decision;

import io.github.paveldemyanenko.skillguard.autoconfigure.SkillStarterAutoConfiguration;
import io.github.paveldemyanenko.skillguard.policy.NoOpSkillPolicyValidator;
import io.github.paveldemyanenko.skillguard.policy.SkillPolicyValidator;
import org.junit.jupiter.api.Test;
import org.springframework.ai.decision.DecisionModel;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

class SkillPolicyDecisionAutoConfigurationTest {

	private final ApplicationContextRunner runner = new ApplicationContextRunner().withConfiguration(
			AutoConfigurations.of(SkillPolicyDecisionAutoConfiguration.class, SkillStarterAutoConfiguration.class));

	@Test
	void decisionValidatorWinsWhenModelPresent() {
		this.runner.withBean(DecisionModel.class, () -> mock(DecisionModel.class))
				.run(context -> assertThat(context.getBean(SkillPolicyValidator.class))
						.isInstanceOf(DecisionModelSkillPolicyValidator.class));
	}

	@Test
	void noOpWithoutDecisionModel() {
		this.runner.run(context -> assertThat(context.getBean(SkillPolicyValidator.class))
				.isInstanceOf(NoOpSkillPolicyValidator.class));
	}

	@Test
	void customValidatorTakesPrecedence() {
		SkillPolicyValidator custom = (definition, text) -> io.github.paveldemyanenko.skillguard.policy.PolicyVerdict.allow();
		this.runner.withBean(DecisionModel.class, () -> mock(DecisionModel.class))
				.withBean(SkillPolicyValidator.class, () -> custom)
				.run(context -> assertThat(context.getBean(SkillPolicyValidator.class)).isSameAs(custom));
	}
}