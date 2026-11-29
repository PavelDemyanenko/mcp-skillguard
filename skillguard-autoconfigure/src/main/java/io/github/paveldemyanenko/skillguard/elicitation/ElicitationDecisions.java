package io.github.paveldemyanenko.skillguard.elicitation;

import java.security.MessageDigest;
import java.nio.charset.StandardCharsets;
import java.util.Map;

import io.github.paveldemyanenko.skillguard.core.SkillDefinition;
import org.jspecify.annotations.Nullable;

/**
 * Shared decision logic for Elicitation responses (fail-closed).
 * Used by both Modern and Legacy handlers.
 */
public final class ElicitationDecisions {

	private ElicitationDecisions() {
	}

	/**
	 * Computes the outcome for form strategies.
	 * @param action Action name (ACCEPT / DECLINE / CANCEL)
	 * @param content form response fields (never logged)
	 * @param definition skill model
	 * @param expectedChallengeHash SHA-256 of the expected challenge token (CHALLENGE_TEXT_FORM)
	 * @return confirmation outcome
	 */
	public static ElicitationOutcome decide(String action, @Nullable Map<String, Object> content,
			SkillDefinition definition, @Nullable String expectedChallengeHash) {
		if ("DECLINE".equals(action)) {
			return ElicitationOutcome.DECLINED;
		}
		if ("CANCEL".equals(action)) {
			return ElicitationOutcome.CANCELLED;
		}
		if (!"ACCEPT".equals(action)) {
			return ElicitationOutcome.CANCELLED;
		}
		Map<String, Object> fields = content == null ? Map.of() : content;
		return switch (definition.elicitationStrategy()) {
			case BOOLEAN_FORM -> Boolean.TRUE.equals(fields.get("confirmed")) ? ElicitationOutcome.ACCEPTED
					: ElicitationOutcome.CONFIRMED_FALSE;
			case CHALLENGE_TEXT_FORM -> {
				Object submitted = fields.get(definition.challengeFieldName());
				if (!(submitted instanceof String value) || expectedChallengeHash == null) {
					yield ElicitationOutcome.CHALLENGE_MISMATCH;
				}
				String submittedHash = io.github.paveldemyanenko.skillguard.audit.SkillAuditLogger.sha256(value);
				yield constantTimeEquals(submittedHash, expectedChallengeHash) ? ElicitationOutcome.ACCEPTED
						: ElicitationOutcome.CHALLENGE_MISMATCH;
			}
			case URL_REDIRECT -> ElicitationOutcome.CANCELLED;
		};
	}

	/** Constant-time comparison. */
	public static boolean constantTimeEquals(String a, String b) {
		return MessageDigest.isEqual(a.getBytes(StandardCharsets.UTF_8), b.getBytes(StandardCharsets.UTF_8));
	}
}