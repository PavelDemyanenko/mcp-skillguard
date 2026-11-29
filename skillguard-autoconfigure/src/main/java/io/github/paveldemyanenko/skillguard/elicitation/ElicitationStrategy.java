package io.github.paveldemyanenko.skillguard.elicitation;

/**
 * Human-in-the-loop confirmation strategy.
 */
public enum ElicitationStrategy {

	/** Flat form with a required boolean {@code confirmed} and optional {@code comment}. */
	BOOLEAN_FORM,

	/** Flat form with a required string field matched exactly against the challenge token. */
	CHALLENGE_TEXT_FORM,

	/** One-time link to a protected external page outside the LLM context (ELICITATION_URL). */
	URL_REDIRECT
}