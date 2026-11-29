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
 * Аудит-логирование без утечек данных.
 *
 * <p>На уровнях INFO/WARN/ERROR никогда не логируются: тексты инструкций, значения
 * operationContext, поля ElicitResult.content() и одноразовые URL-токены.
 * principalId публикуется только как SHA-256 хэш.
 */
public class SkillAuditLogger {

	private static final Logger logger = LoggerFactory.getLogger(SkillAuditLogger.class);

	/** Факт вызова/чтения скилла. */
	public void invocation(String skillName, PublicationChannel channel, @Nullable Object correlationId,
			SkillPrincipal principal, @Nullable String clientName, boolean requireConfirmation) {
		logger.info("skill invocation: skill={}, channel={}, correlationId={}, tenantId={}, principalHash={}, "
				+ "clientName={}, requireConfirmation={}", skillName, channel, correlationId, principal.tenantId(),
				principalHash(principal.id()), clientName, requireConfirmation);
	}

	/** Исход Elicitation. */
	public void elicitationOutcome(String skillName, ElicitationStrategy strategy, ElicitationOutcome outcome,
			long durationMs) {
		logger.info("skill elicitation: skill={}, strategy={}, outcome={}, durationMs={}", skillName, strategy,
				outcome, durationMs);
	}

	/** Предупреждение политики (AUDIT_ONLY / UNSUPPORTED_WARN) без чувствительных данных. */
	public void policyWarning(String skillName, String reason) {
		logger.warn("skill policy warning: skill={}, reason={}", skillName, reason);
	}

	/** SHA-256 хэш идентификатора пользователя для аудита и метрик. */
	public static @Nullable String principalHash(@Nullable String principalId) {
		if (principalId == null) {
			return null;
		}
		return sha256(principalId);
	}

	/** SHA-256 hex произвольной строки (UTF-8). */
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