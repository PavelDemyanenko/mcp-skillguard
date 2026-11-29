package io.github.paveldemyanenko.skillguard.elicitation;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Duration;
import java.util.HexFormat;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import io.github.paveldemyanenko.skillguard.audit.SkillAuditLogger;
import io.github.paveldemyanenko.skillguard.core.LoadedSkill;
import io.github.paveldemyanenko.skillguard.core.PublicationChannel;
import io.github.paveldemyanenko.skillguard.core.SkillDefinition;
import io.github.paveldemyanenko.skillguard.core.SkillPrincipal;
import io.github.paveldemyanenko.skillguard.core.SkillPrincipalResolver;
import io.github.paveldemyanenko.skillguard.core.SkillRegistry;
import io.github.paveldemyanenko.skillguard.metrics.SkillMetrics;
import io.modelcontextprotocol.json.McpJsonMapper;
import io.modelcontextprotocol.modern.McpSchema.CallToolOutcome;
import io.modelcontextprotocol.modern.McpSchema.CallToolRequest;
import io.modelcontextprotocol.modern.McpSchema.CallToolResult;
import io.modelcontextprotocol.modern.McpSchema.ElicitFormRequest;
import io.modelcontextprotocol.modern.McpSchema.ElicitResult;
import io.modelcontextprotocol.modern.McpSchema.InputRequiredResult;
import io.modelcontextprotocol.modern.McpSchema.TextContent;
import io.modelcontextprotocol.modern.server.InputResponses;
import io.modelcontextprotocol.modern.server.McpRequestContext;
import io.modelcontextprotocol.modern.server.RequestStateCodec;
import org.jspecify.annotations.Nullable;

/**
 * Stateless MRTR Elicitation handler for the Modern MCP protocol 2026-07-28.
 *
 * <p>The first call returns {@link InputRequiredResult} with a sealed requestState;
 * the repeated call with {@code inputResponses} and {@code requestState} verifies the signature, lifetime
 * and binding to skillName / operationContext / challenge / principalId, then completes the operation.
 * Any failure is fail-closed: the instruction is not returned.
 */
public class ModernMrtrElicitationHandler {

	/** inputRequests/inputResponses key for the confirmation. */
	public static final String CONFIRMATION_KEY = "confirmation";

	private static final String CANCELLED_TEMPLATE = "Operation cancelled by confirmation policy (outcome=%s). "
			+ "Stop this operation immediately; the skill instruction was not returned.";

	private final SkillRegistry registry;

	private final SkillPrincipalResolver principalResolver;

	private final OperationContextSanitizer sanitizer;

	private final RequestStateCodec requestStateCodec;

	private final McpJsonMapper jsonMapper;

	private final SkillMetrics metrics;

	private final SkillAuditLogger auditLogger;

	private final @Nullable UrlElicitationVerifier urlVerifier;

	public ModernMrtrElicitationHandler(SkillRegistry registry, SkillPrincipalResolver principalResolver,
			OperationContextSanitizer sanitizer, RequestStateCodec requestStateCodec, McpJsonMapper jsonMapper,
			SkillMetrics metrics, SkillAuditLogger auditLogger, @Nullable UrlElicitationVerifier urlVerifier) {
		this.registry = registry;
		this.principalResolver = principalResolver;
		this.sanitizer = sanitizer;
		this.requestStateCodec = requestStateCodec;
		this.jsonMapper = jsonMapper;
		this.metrics = metrics;
		this.auditLogger = auditLogger;
		this.urlVerifier = urlVerifier;
	}

	/** Handles a fallback tool call (both MRTR rounds). */
	public CallToolOutcome handle(McpRequestContext ctx, CallToolRequest request) {
		long startNanos = System.nanoTime();
		SkillPrincipal principal = this.principalResolver.resolve(ctx.transportContext());
		String skillName = request.name();
		Optional<LoadedSkill> visible = this.registry.getVisible(skillName, principal);
		if (visible.isEmpty()) {
			this.metrics.invocation(skillName, PublicationChannel.TOOL_FALLBACK.name(), "NOT_FOUND");
			return error("Unknown skill: " + skillName);
		}
		LoadedSkill skill = visible.get();
		SkillDefinition definition = skill.definition();
		this.auditLogger.invocation(skillName, PublicationChannel.TOOL_FALLBACK, ctx.requestId(), principal,
				ctx.clientInfo() == null ? null : ctx.clientInfo().name(), definition.requireConfirmation());

		String context = this.sanitizer.sanitize(stringArgument(request.arguments(), "operationContext"));
		String contextHash = sha256(context);

		if (!definition.requireConfirmation()) {
			return accepted(skill, definition, startNanos);
		}

		CallToolOutcome outcome;
		if (request.requestState() != null) {
			outcome = secondRound(ctx, request, definition, skill, principal, contextHash);
		}
		else {
			outcome = firstRound(ctx, request, definition, principal, contextHash);
		}
		this.metrics.overheadDuration(skillName, PublicationChannel.TOOL_FALLBACK.name(),
				Duration.ofNanos(System.nanoTime() - startNanos));
		return outcome;
	}

	private CallToolOutcome firstRound(McpRequestContext ctx, CallToolRequest request, SkillDefinition definition,
			SkillPrincipal principal, String contextHash) {
		String challengeHash = null;
		String requestId = null;
		if (definition.elicitationStrategy() == ElicitationStrategy.CHALLENGE_TEXT_FORM) {
			String expected = stringArgument(request.arguments(), definition.challengeFieldName());
			if (expected == null || expected.isBlank()) {
				return error("Missing required argument: " + definition.challengeFieldName());
			}
			challengeHash = sha256(expected);
		}
		if (definition.elicitationStrategy() == ElicitationStrategy.URL_REDIRECT) {
			if (this.urlVerifier == null) {
				throw new IllegalStateException("URL_REDIRECT requires a UrlElicitationVerifier bean");
			}
			requestId = UUID.randomUUID().toString();
		}
		RequestStatePayload payload = new RequestStatePayload(RequestStatePayload.VERSION, definition.name(),
				contextHash, challengeHash, SkillAuditLogger.principalHash(principal.id()), requestId,
				definition.elicitationStrategy().name());
		String sealed = this.requestStateCodec.seal(ctx, payload.toJson());

		InputRequiredResult.Builder builder = InputRequiredResult.builder().requestState(sealed);
		String message = definition.effectiveConfirmationPrompt();
		switch (definition.elicitationStrategy()) {
			case BOOLEAN_FORM -> builder.elicit(CONFIRMATION_KEY,
					ElicitFormRequest.builder(message, ElicitationSchemas.booleanForm()).build());
			case CHALLENGE_TEXT_FORM -> builder.elicit(CONFIRMATION_KEY,
					ElicitFormRequest.builder(message,
							ElicitationSchemas.challengeForm(definition.challengeFieldName())).build());
			case URL_REDIRECT -> builder.elicitUrl(CONFIRMATION_KEY, message,
					definition.confirmationUrlTemplate().replace("{requestId}", requestId));
		}
		return builder.build();
	}

	private CallToolOutcome secondRound(McpRequestContext ctx, CallToolRequest request, SkillDefinition definition,
			LoadedSkill skill, SkillPrincipal principal, String contextHash) {
		long startNanos = System.nanoTime();
		String sealed = request.requestState();
		String opened = this.requestStateCodec.open(ctx, sealed);
		if (opened == null) {
			Long expiry = RequestStatePayload.outerExpiry(sealed);
			ElicitationOutcome outcome = expiry != null && expiry < System.currentTimeMillis()
					? ElicitationOutcome.STATE_EXPIRED : ElicitationOutcome.STATE_INVALID;
			return cancelled(definition, outcome, startNanos);
		}
		RequestStatePayload payload = RequestStatePayload.fromJson(opened);
		if (payload == null || payload.v() != RequestStatePayload.VERSION
				|| !payload.skillName().equals(definition.name())
				|| !payload.strategy().equals(definition.elicitationStrategy().name())
				|| !ElicitationDecisions.constantTimeEquals(payload.contextHash(), contextHash)
				|| !java.util.Objects.equals(payload.principalHash(), SkillAuditLogger.principalHash(principal.id()))) {
			return cancelled(definition, ElicitationOutcome.STATE_INVALID, startNanos);
		}

		if (definition.elicitationStrategy() == ElicitationStrategy.URL_REDIRECT) {
			UrlVerification verification = this.urlVerifier.verify(payload.requestId(), principal);
			if (!verification.completed()) {
				return cancelled(definition, ElicitationOutcome.CANCELLED, startNanos);
			}
			if (!verification.userMatches()) {
				return cancelled(definition, ElicitationOutcome.URL_USER_MISMATCH, startNanos);
			}
			return accepted(skill, definition, startNanos);
		}

		ElicitResult elicitation = InputResponses.get(request.inputResponses(), CONFIRMATION_KEY, ElicitResult.class,
				this.jsonMapper);
		if (elicitation == null) {
			return cancelled(definition, ElicitationOutcome.STATE_INVALID, startNanos);
		}
		ElicitationOutcome outcome = ElicitationDecisions.decide(elicitation.action().name(), elicitation.content(),
				definition, payload.challengeHash());
		if (outcome.isAccepted()) {
			return accepted(skill, definition, startNanos);
		}
		return cancelled(definition, outcome, startNanos);
	}

	private CallToolOutcome accepted(LoadedSkill skill, SkillDefinition definition, long startNanos) {
		long durationMs = (System.nanoTime() - startNanos) / 1_000_000;
		this.auditLogger.elicitationOutcome(definition.name(), definition.elicitationStrategy(),
				ElicitationOutcome.ACCEPTED, durationMs);
		this.metrics.elicitationDuration(definition.name(), definition.elicitationStrategy().name(),
				ElicitationOutcome.ACCEPTED.name(), Duration.ofMillis(durationMs));
		this.metrics.invocation(definition.name(), PublicationChannel.TOOL_FALLBACK.name(),
				ElicitationOutcome.ACCEPTED.name());
		return CallToolResult.builder().addContent(TextContent.builder(skill.instructionText()).build())
				.isError(false).build();
	}

	private CallToolOutcome cancelled(SkillDefinition definition, ElicitationOutcome outcome, long startNanos) {
		long durationMs = (System.nanoTime() - startNanos) / 1_000_000;
		this.auditLogger.elicitationOutcome(definition.name(), definition.elicitationStrategy(), outcome, durationMs);
		this.metrics.elicitationDuration(definition.name(), definition.elicitationStrategy().name(), outcome.name(),
				Duration.ofMillis(durationMs));
		this.metrics.invocation(definition.name(), PublicationChannel.TOOL_FALLBACK.name(), outcome.name());
		return error(String.format(CANCELLED_TEMPLATE, outcome));
	}

	private static CallToolResult error(String message) {
		return CallToolResult.builder().addContent(TextContent.builder(message).build()).isError(true).build();
	}

	private static @Nullable String stringArgument(@Nullable Map<String, Object> arguments, String key) {
		if (arguments == null) {
			return null;
		}
		return arguments.get(key) instanceof String value ? value : null;
	}

	private static String sha256(String value) {
		try {
			return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
					.digest(value.getBytes(StandardCharsets.UTF_8)));
		}
		catch (java.security.NoSuchAlgorithmException ex) {
			throw new IllegalStateException("SHA-256 unavailable", ex);
		}
	}
}