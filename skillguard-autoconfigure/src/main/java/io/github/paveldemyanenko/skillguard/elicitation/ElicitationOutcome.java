package io.github.paveldemyanenko.skillguard.elicitation;

/**
 * Typed Elicitation outcomes for audit and metrics.
 */
public enum ElicitationOutcome {

	/** Confirmation received, instruction returned. */
	ACCEPTED,

	/** Action.ACCEPT but {@code confirmed=false}. */
	CONFIRMED_FALSE,

	/** Challenge text did not match the expected value. */
	CHALLENGE_MISMATCH,

	/** The user who completed the URL confirmation does not match the request initiator. */
	URL_USER_MISMATCH,

	/** Action.DECLINE. */
	DECLINED,

	/** Action.CANCEL. */
	CANCELLED,

	/** requestState lifetime expired / Legacy wait timeout. */
	STATE_EXPIRED,

	/** requestState signature invalid or context binding broken. */
	STATE_INVALID,

	/** User response wait timeout (Legacy). */
	TIMEOUT,

	/** Client does not support Elicitation, FAIL policy. */
	UNSUPPORTED_FAIL,

	/** Client does not support Elicitation, SKIP policy. */
	UNSUPPORTED_SKIP,

	/** Client does not support Elicitation, WARN policy. */
	UNSUPPORTED_WARN;

	/** {@code true} if the outcome means the instruction was returned. */
	public boolean isAccepted() {
		return this == ACCEPTED;
	}
}