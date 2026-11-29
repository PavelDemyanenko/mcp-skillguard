package io.github.paveldemyanenko.skillguard.policy;

/**
 * Skill blocked by the policy validator in ENFORCE mode (fail-closed).
 */
public class SkillPolicyViolationException extends RuntimeException {

	private final String skillName;

	public SkillPolicyViolationException(String skillName, String reason) {
		super("Skill '" + skillName + "' blocked by policy: " + reason);
		this.skillName = skillName;
	}

	public String getSkillName() {
		return this.skillName;
	}
}