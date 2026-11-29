package io.github.paveldemyanenko.skillguard.audit;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;

import io.github.paveldemyanenko.skillguard.core.PublicationChannel;
import io.github.paveldemyanenko.skillguard.core.SkillPrincipal;
import io.github.paveldemyanenko.skillguard.elicitation.ElicitationOutcome;
import io.github.paveldemyanenko.skillguard.elicitation.ElicitationStrategy;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Leak-free audit logging.
 *
 * <p>Never logged at INFO/WARN/ERROR: instruction texts, operationContext values,
 * ElicitResult.content() fields and one-time URL tokens.
 * principalId is published only as a SHA-256 hash.
 */
public class SkillAuditLogger {

	private static final Logger logger = LoggerFactory.getLogger(SkillAuditLogger.class);

	/** Skill invocation/read event. */
	public void invocation(String skillName, PublicationChannel channel, @Nullable Object correlationId,
			SkillPrincipal principal, @Nullable String clientName, boolean requireConfirmation) {
		logger.info("skill invocation: skill={}, channel={}, correlationId={}, tenantId={}, principalHash={}, "
				+ "clientName={}, requireConfirmation={}", skillName, channel, correlationId, principal.tenantId(),
				principalHash(principal.id()), clientName, requireConfirmation);
	}

	/** Elicitation outcome. */
	public void elicitationOutcome(String skillName, ElicitationStrategy strategy, ElicitationOutcome outcome,
			long durationMs) {
		logger.info("skill elicitation: skill={}, strategy={}, outcome={}, durationMs={}", skillName, strategy,
				outcome, durationMs);
	}

	/** Policy warning (AUDIT_ONLY / UNSUPPORTED_WARN) without sensitive data. */
	public void policyWarning(String skillName, String reason) {
		logger.warn("skill policy warning: skill={}, reason={}", skillName, reason);
	}

	/** SHA-256 hash of the user identifier for audit and metrics. */
	public static @Nullable String principalHash(@Nullable String principalId) {
		if (principalId == null) {
			return null;
		}
		return sha256(principalId);
	}

	/** SHA-256 hex of an arbitrary string (UTF-8). */
	public static String sha256(String value) {
		try {
			return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
					.digest(value.getBytes(StandardCharsets.UTF_8)));
		}
		catch (NoSuchAlgorithmException ex) {
			throw new IllegalStateException("SHA-256 unavailable", ex);
		}
	}
}