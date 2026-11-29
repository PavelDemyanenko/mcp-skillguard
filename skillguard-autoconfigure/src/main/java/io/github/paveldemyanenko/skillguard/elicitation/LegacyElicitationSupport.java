package io.github.paveldemyanenko.skillguard.elicitation;

import java.time.Duration;
import java.util.Map;
import java.util.UUID;

import io.github.paveldemyanenko.skillguard.audit.SkillAuditLogger;
import io.github.paveldemyanenko.skillguard.core.LoadedSkill;
import io.github.paveldemyanenko.skillguard.core.PublicationChannel;
import io.github.paveldemyanenko.skillguard.core.SkillDefinition;
import io.github.paveldemyanenko.skillguard.metrics.SkillMetrics;
import io.modelcontextprotocol.spec.McpSchema.CallToolResult;
import io.modelcontextprotocol.spec.McpSchema.ElicitFormRequest;
import io.modelcontextprotocol.spec.McpSchema.ElicitRequest;
import io.modelcontextprotocol.spec.McpSchema.ElicitUrlRequest;
import org.jspecify.annotations.Nullable;

/**
 * Shared operations of Legacy Elicitation handlers: building classic-schema requests
 * (2025-06-18 / 2025-11-25), outcome mapping and fail-closed responses.
 */
public final class LegacyElicitationSupport {

	private static final String CANCELLED_TEMPLATE = "Operation cancelled by confirmation policy (outcome=%s). "
			+ "Stop this operation immediately; the skill instruction was not returned.";

	private LegacyElicitationSupport() {
	}

	/** Builds a classic ElicitRequest for the skill strategy. */
	public static ElicitRequest elicitationRequest(SkillDefinition definition, @Nullable String requestId) {
		String message = definition.effectiveConfirmationPrompt();
		return switch (definition.elicitationStrategy()) {
			case BOOLEAN_FORM -> ElicitFormRequest.builder(message, ElicitationSchemas.booleanForm()).build();
			case CHALLENGE_TEXT_FORM -> ElicitFormRequest
					.builder(message, ElicitationSchemas.challengeForm(definition.challengeFieldName())).build();
			case URL_REDIRECT -> ElicitUrlRequest.builder(message,
					definition.confirmationUrlTemplate().replace("{requestId}", requestId), requestId).build();
		};
	}

	/** New URL confirmation identifier. */
	public static String newRequestId() {
		return UUID.randomUUID().toString();
	}

	public static CallToolResult instruction(LoadedSkill skill) {
		return new CallToolResult.Builder().addTextContent(skill.instructionText()).isError(false).build();
	}

	public static CallToolResult error(String message) {
		return new CallToolResult.Builder().addTextContent(message).isError(true).build();
	}

	public static CallToolResult accepted(SkillDefinition definition, LoadedSkill skill, SkillMetrics metrics,
			SkillAuditLogger audit, long startNanos) {
		long durationMs = (System.nanoTime() - startNanos) / 1_000_000;
		audit.elicitationOutcome(definition.name(), definition.elicitationStrategy(), ElicitationOutcome.ACCEPTED,
				durationMs);
		metrics.elicitationDuration(definition.name(), definition.elicitationStrategy().name(),
				ElicitationOutcome.ACCEPTED.name(), Duration.ofMillis(durationMs));
		metrics.invocation(definition.name(), PublicationChannel.TOOL_FALLBACK.name(),
				ElicitationOutcome.ACCEPTED.name());
		return instruction(skill);
	}

	public static CallToolResult cancelled(SkillDefinition definition, ElicitationOutcome outcome, SkillMetrics metrics,
			SkillAuditLogger audit, long startNanos) {
		long durationMs = (System.nanoTime() - startNanos) / 1_000_000;
		audit.elicitationOutcome(definition.name(), definition.elicitationStrategy(), outcome, durationMs);
		metrics.elicitationDuration(definition.name(), definition.elicitationStrategy().name(), outcome.name(),
				Duration.ofMillis(durationMs));
		metrics.invocation(definition.name(), PublicationChannel.TOOL_FALLBACK.name(), outcome.name());
		return error(String.format(CANCELLED_TEMPLATE, outcome));
	}

	/** Outcome for an unsupported client according to the policy. */
	public static ElicitationOutcome unsupportedOutcome(UnsupportedElicitationPolicy policy) {
		return switch (policy) {
			case FAIL -> ElicitationOutcome.UNSUPPORTED_FAIL;
			case SKIP -> ElicitationOutcome.UNSUPPORTED_SKIP;
			case WARN -> ElicitationOutcome.UNSUPPORTED_WARN;
		};
	}

	/** String argument from a classic request. */
	public static @Nullable String stringArgument(@Nullable Map<String, Object> arguments, String key) {
		if (arguments == null) {
			return null;
		}
		return arguments.get(key) instanceof String value ? value : null;
	}
}