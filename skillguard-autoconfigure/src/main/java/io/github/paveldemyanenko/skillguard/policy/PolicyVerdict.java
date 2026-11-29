package io.github.paveldemyanenko.skillguard.policy;

/**
 * Result of a skill policy check.
 *
 * @param compliant {@code true} if no violations were found
 * @param reason violation description for audit; must not contain instruction text or secrets
 */
public record PolicyVerdict(boolean compliant, String reason) {

	private static final PolicyVerdict COMPLIANT = new PolicyVerdict(true, "");

	/** Check passed. */
	public static PolicyVerdict allow() {
		return COMPLIANT;
	}

	/** Violation found. */
	public static PolicyVerdict violation(String reason) {
		return new PolicyVerdict(false, reason);
	}
}