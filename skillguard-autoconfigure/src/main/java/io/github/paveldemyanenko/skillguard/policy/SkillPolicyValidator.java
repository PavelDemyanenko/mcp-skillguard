package io.github.paveldemyanenko.skillguard.policy;

import io.github.paveldemyanenko.skillguard.core.SkillDefinition;

/**
 * SPI for checking skills for prompt injections and forbidden patterns before publication.
 *
 * <p>Invoked at application startup and on every runtime registration via
 * {@code SkillRegistry.register(...)} — never on the tool call hot path.
 * The reference implementation on the Spring AI Decision Models API lives in the optional module
 * {@code skillguard-policy-decision}.
 */
public interface SkillPolicyValidator {

	/**
	 * Checks a skill before publication.
	 * @param definition skill model
	 * @param instructionText loaded instruction text (may contain sensitive data —
	 * do not log)
	 * @return check verdict
	 */
	PolicyVerdict validate(SkillDefinition definition, String instructionText);
}