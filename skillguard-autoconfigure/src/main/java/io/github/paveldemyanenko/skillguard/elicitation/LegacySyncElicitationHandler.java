package io.github.paveldemyanenko.skillguard.elicitation;

import java.time.Duration;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

import io.github.paveldemyanenko.skillguard.audit.SkillAuditLogger;
import io.github.paveldemyanenko.skillguard.core.LoadedSkill;
import io.github.paveldemyanenko.skillguard.core.PublicationChannel;
import io.github.paveldemyanenko.skillguard.core.SkillDefinition;
import io.github.paveldemyanenko.skillguard.core.SkillPrincipal;
import io.github.paveldemyanenko.skillguard.core.SkillPrincipalResolver;
import io.github.paveldemyanenko.skillguard.core.SkillRegistry;
import io.github.paveldemyanenko.skillguard.metrics.SkillMetrics;
import io.modelcontextprotocol.server.McpSyncServerExchange;
import io.modelcontextprotocol.spec.McpSchema.CallToolRequest;
import io.modelcontextprotocol.spec.McpSchema.CallToolResult;
import io.modelcontextprotocol.spec.McpSchema.ClientCapabilities;
import io.modelcontextprotocol.spec.McpSchema.ElicitResult;
import org.jspecify.annotations.Nullable;

/**
 * Legacy Sync-адаптер Elicitation: {@code McpSyncServerExchange.createElicitation}
 * с настраиваемым таймаутом и политикой on-elicitation-unsupported. Fail-closed.
 */
public class LegacySyncElicitationHandler implements AutoCloseable {

	private final SkillRegistry registry;

	private final SkillPrincipalResolver principalResolver;

	private final OperationContextSanitizer sanitizer;

	private final SkillMetrics metrics;

	private final SkillAuditLogger auditLogger;

	private final @Nullable UrlElicitationVerifier urlVerifier;

	private final Duration timeout;

	private final UnsupportedElicitationPolicy unsupportedPolicy;

	private final ExecutorService executor = Executors.newVirtualThreadPerTaskExecutor();

	public LegacySyncElicitationHandler(SkillRegistry registry, SkillPrincipalResolver principalResolver,
			OperationContextSanitizer sanitizer, SkillMetrics metrics, SkillAuditLogger auditLogger,
			@Nullable UrlElicitationVerifier urlVerifier, Duration timeout,
			UnsupportedElicitationPolicy unsupportedPolicy) {
		this.registry = registry;
		this.principalResolver = principalResolver;
		this.sanitizer = sanitizer;
		this.metrics = metrics;
		this.auditLogger = auditLogger;
		this.urlVerifier = urlVerifier;
		this.timeout = timeout;
		this.unsupportedPolicy = unsupportedPolicy;
	}

	public CallToolResult handle(McpSyncServerExchange exchange, CallToolRequest request) {
		long startNanos = System.nanoTime();
		SkillPrincipal principal = this.principalResolver.resolve(exchange.transportContext());
		Optional<LoadedSkill> visible = this.registry.getVisible(request.name(), principal);
		if (visible.isEmpty()) {
			this.metrics.invocation(request.name(), PublicationChannel.TOOL_FALLBACK.name(), "NOT_FOUND");
			return LegacyElicitationSupport.error("Unknown skill: " + request.name());
		}
		LoadedSkill skill = visible.get();
		SkillDefinition definition = skill.definition();
		this.auditLogger.invocation(definition.name(), PublicationChannel.TOOL_FALLBACK, null, principal, null,
				definition.requireConfirmation());
		this.sanitizer.sanitize(LegacyElicitationSupport.stringArgument(request.arguments(), "operationContext"));

		if (!definition.requireConfirmation()) {
			return LegacyElicitationSupport.accepted(definition, skill, this.metrics, this.auditLogger, startNanos);
		}

		ClientCapabilities capabilities = exchange.getClientCapabilities();
		if (capabilities == null || capabilities.elicitation() == null) {
			ElicitationOutcome outcome = LegacyElicitationSupport.unsupportedOutcome(this.unsupportedPolicy);
			if (this.unsupportedPolicy == UnsupportedElicitationPolicy.FAIL) {
				return LegacyElicitationSupport.cancelled(definition, outcome, this.metrics, this.auditLogger,
						startNanos);
			}
			if (this.unsupportedPolicy == UnsupportedElicitationPolicy.WARN) {
				this.auditLogger.policyWarning(definition.name(), "elicitation unsupported by client (WARN policy)");
			}
			this.metrics.elicitationDuration(definition.name(), definition.elicitationStrategy().name(),
					outcome.name(), Duration.ZERO);
			return LegacyElicitationSupport.instruction(skill);
		}

		String requestId = null;
		String challengeHash = null;
		if (definition.elicitationStrategy() == ElicitationStrategy.URL_REDIRECT) {
			if (this.urlVerifier == null) {
				throw new IllegalStateException("URL_REDIRECT requires a UrlElicitationVerifier bean");
			}
			requestId = LegacyElicitationSupport.newRequestId();
		}
		if (definition.elicitationStrategy() == ElicitationStrategy.CHALLENGE_TEXT_FORM) {
			String expected = LegacyElicitationSupport.stringArgument(request.arguments(),
					definition.challengeFieldName());
			if (expected == null || expected.isBlank()) {
				return LegacyElicitationSupport.error("Missing required argument: " + definition.challengeFieldName());
			}
			challengeHash = SkillAuditLogger.sha256(expected);
		}

		ElicitResult result;
		try {
			var elicitationRequest = LegacyElicitationSupport.elicitationRequest(definition, requestId);
			result = CompletableFuture.supplyAsync(() -> exchange.createElicitation(elicitationRequest), this.executor)
					.get(this.timeout.toMillis(), TimeUnit.MILLISECONDS);
		}
		catch (TimeoutException ex) {
			return LegacyElicitationSupport.cancelled(definition, ElicitationOutcome.TIMEOUT, this.metrics,
					this.auditLogger, startNanos);
		}
		catch (ExecutionException ex) {
			return LegacyElicitationSupport.cancelled(definition, ElicitationOutcome.CANCELLED, this.metrics,
					this.auditLogger, startNanos);
		}
		catch (InterruptedException ex) {
			Thread.currentThread().interrupt();
			return LegacyElicitationSupport.cancelled(definition, ElicitationOutcome.CANCELLED, this.metrics,
					this.auditLogger, startNanos);
		}

		if (definition.elicitationStrategy() == ElicitationStrategy.URL_REDIRECT) {
			if (result.action() != ElicitResult.Action.ACCEPT) {
				return LegacyElicitationSupport.cancelled(definition,
						result.action() == ElicitResult.Action.DECLINE ? ElicitationOutcome.DECLINED
								: ElicitationOutcome.CANCELLED,
						this.metrics, this.auditLogger, startNanos);
			}
			UrlVerification verification = this.urlVerifier.verify(requestId, principal);
			if (!verification.completed()) {
				return LegacyElicitationSupport.cancelled(definition, ElicitationOutcome.CANCELLED, this.metrics,
						this.auditLogger, startNanos);
			}
			if (!verification.userMatches()) {
				return LegacyElicitationSupport.cancelled(definition, ElicitationOutcome.URL_USER_MISMATCH,
						this.metrics, this.auditLogger, startNanos);
			}
			return LegacyElicitationSupport.accepted(definition, skill, this.metrics, this.auditLogger, startNanos);
		}

		ElicitationOutcome outcome = ElicitationDecisions.decide(result.action().name(), result.content(), definition,
				challengeHash);
		if (outcome.isAccepted()) {
			return LegacyElicitationSupport.accepted(definition, skill, this.metrics, this.auditLogger, startNanos);
		}
		return LegacyElicitationSupport.cancelled(definition, outcome, this.metrics, this.auditLogger, startNanos);
	}

	@Override
	public void close() {
		this.executor.close();
	}
}