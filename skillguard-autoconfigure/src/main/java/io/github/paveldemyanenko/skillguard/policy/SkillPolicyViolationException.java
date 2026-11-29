package io.github.paveldemyanenko.skillguard.policy;

/**
 * Скилл заблокирован policy-валидатором в режиме ENFORCE (fail-closed).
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