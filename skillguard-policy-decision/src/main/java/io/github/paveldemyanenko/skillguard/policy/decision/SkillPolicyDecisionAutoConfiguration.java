package io.github.paveldemyanenko.skillguard.policy.decision;

import io.github.paveldemyanenko.skillguard.autoconfigure.SkillStarterAutoConfiguration;
import io.github.paveldemyanenko.skillguard.autoconfigure.SkillStarterProperties;
import io.github.paveldemyanenko.skillguard.metrics.SkillMetrics;
import io.github.paveldemyanenko.skillguard.policy.SkillPolicyValidator;
import org.springframework.ai.decision.DecisionModel;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;

/**
 * Auto-configuration of the optional policy module: registers
 * {@link DecisionModelSkillPolicyValidator} when a {@link DecisionModel} bean is present
 * (e.g. local Ollama). Takes precedence over the base starter's NoOp validator.
 */
@AutoConfiguration(before = SkillStarterAutoConfiguration.class)
@ConditionalOnClass(DecisionModel.class)
@ConditionalOnBean(DecisionModel.class)
@ConditionalOnProperty(prefix = "mcp.skill", name = "enabled", havingValue = "true", matchIfMissing = true)
public class SkillPolicyDecisionAutoConfiguration {

	@Bean
	@ConditionalOnMissingBean(SkillPolicyValidator.class)
	public DecisionModelSkillPolicyValidator decisionModelSkillPolicyValidator(DecisionModel decisionModel,
			SkillStarterProperties properties, SkillMetrics metrics) {
		return new DecisionModelSkillPolicyValidator(decisionModel, properties.getPolicy().getMinConfidence(), metrics);
	}
}