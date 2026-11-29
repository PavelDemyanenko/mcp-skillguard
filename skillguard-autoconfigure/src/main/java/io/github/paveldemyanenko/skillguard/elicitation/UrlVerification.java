package io.github.paveldemyanenko.skillguard.elicitation;

/**
 * URL confirmation verification result.
 *
 * @param completed the link confirmation is completed
 * @param userMatches the completing user cryptographically matches the request initiator
 */
public record UrlVerification(boolean completed, boolean userMatches) {

	/** Confirmation completed and the user matches. */
	public static UrlVerification matched() {
		return new UrlVerification(true, true);
	}

	/** Confirmation completed but the user does not match (confused deputy). */
	public static UrlVerification userMismatch() {
		return new UrlVerification(true, false);
	}

	/** Confirmation not completed yet. */
	public static UrlVerification pending() {
		return new UrlVerification(false, false);
	}
}