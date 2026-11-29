package io.github.paveldemyanenko.skillguard.policy;

/**
 * Skill policy validation mode.
 */
public enum PolicyMode {

	/** Validation disabled. */
	OFF,

	/** Violations are flagged with a warning; the skill is published. */
	AUDIT_ONLY,

	/** Violations block publication (fail-closed). */
	ENFORCE
}