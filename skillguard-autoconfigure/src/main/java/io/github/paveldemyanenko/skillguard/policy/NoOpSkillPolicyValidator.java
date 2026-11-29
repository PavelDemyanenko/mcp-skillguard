package io.github.paveldemyanenko.skillguard.policy;

import io.github.paveldemyanenko.skillguard.core.SkillDefinition;

/**
 * Default validator: allows every skill.
 *
 * <p>For production add {@code skillguard-policy-decision} or your own bean
 * {@link SkillPolicyValidator}.
 */
public class NoOpSkillPolicyValidator implements SkillPolicyValidator {

	@Override
	public PolicyVerdict validate(SkillDefinition definition, String instructionText) {
		return PolicyVerdict.allow();
	}
}