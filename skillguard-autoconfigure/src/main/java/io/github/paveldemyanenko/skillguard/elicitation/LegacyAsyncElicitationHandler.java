package io.github.paveldemyanenko.skillguard.elicitation;

import java.time.Duration;
import java.util.Optional;
import java.util.concurrent.TimeoutException;

import io.github.paveldemyanenko.skillguard.audit.SkillAuditLogger;
import io.github.paveldemyanenko.skillguard.core.LoadedSkill;
import io.github.paveldemyanenko.skillguard.core.PublicationChannel;
import io.github.paveldemyanenko.skillguard.core.SkillDefinition;
import io.github.paveldemyanenko.skillguard.core.SkillPrincipal;
import io.github.paveldemyanenko.skillguard.core.SkillPrincipalResolver;
import io.github.paveldemyanenko.skillguard.core.SkillRegistry;
import io.github.paveldemyanenko.skillguard.metrics.SkillMetrics;
import io.modelcontextprotocol.server.McpAsyncServerExchange;
import io.modelcontextprotocol.spec.McpSchema.CallToolRequest;
import io.modelcontextprotocol.spec.McpSchema.CallToolResult;
import io.modelcontextprotocol.spec.McpSchema.ClientCapabilities;
import io.modelcontextprotocol.spec.McpSchema.ElicitResult;
import org.jspecify.annotations.Nullable;
import reactor.core.publisher.Mono;
import reactor.core.scheduler.Schedulers;

/**
 * Legacy Async-адаптер Elicitation: {@code McpAsyncServerExchange.createElicitation}
 * с таймаутом и политикой on-elicitation-unsupported. Неблокирующий (NFR WebFlux/BlockHound):
 * вызов внешнего URL-верификатора выполняется на boundedElastic.
 */
public class LegacyAsyncElicitationHandler {

	private final SkillRegistry registry;

	private final SkillPrincipalResolver principalResolver;

	private final OperationContextSanitizer sanitizer;

	private final SkillMetrics metrics;

	private final SkillAuditLogger auditLogger;

	private final @Nullable UrlElicitationVerifier urlVerifier;

	private final Duration timeout;

	private final UnsupportedElicitationPolicy unsupportedPolicy;

	public LegacyAsyncElicitationHandler(SkillRegistry registry, SkillPrincipalResolver principalResolver,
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

	public Mono<CallToolResult> handle(McpAsyncServerExchange exchange, CallToolRequest request) {
		long startNanos = System.nanoTime();
		SkillPrincipal principal = this.principalResolver.resolve(exchange.transportContext());
		Optional<LoadedSkill> visible = this.registry.getVisible(request.name(), principal);
		if (visible.isEmpty()) {
			this.metrics.invocation(request.name(), PublicationChannel.TOOL_FALLBACK.name(), "NOT_FOUND");
			return Mono.just(LegacyElicitationSupport.error("Unknown skill: " + request.name()));
		}
		LoadedSkill skill = visible.get();
		SkillDefinition definition = skill.definition();
		this.auditLogger.invocation(definition.name(), PublicationChannel.TOOL_FALLBACK, null, principal, null,
				definition.requireConfirmation());
		this.sanitizer.sanitize(LegacyElicitationSupport.stringArgument(request.arguments(), "operationContext"));

		if (!definition.requireConfirmation()) {
			return Mono.just(LegacyElicitationSupport.accepted(definition, skill, this.metrics, this.auditLogger,
					startNanos));
		}

		ClientCapabilities capabilities = exchange.getClientCapabilities();
		if (capabilities == null || capabilities.elicitation() == null) {
			ElicitationOutcome outcome = LegacyElicitationSupport.unsupportedOutcome(this.unsupportedPolicy);
			if (this.unsupportedPolicy == UnsupportedElicitationPolicy.FAIL) {
				return Mono.just(LegacyElicitationSupport.cancelled(definition, outcome, this.metrics, this.auditLogger,
						startNanos));
			}
			if (this.unsupportedPolicy == UnsupportedElicitationPolicy.WARN) {
				this.auditLogger.policyWarning(definition.name(), "elicitation unsupported by client (WARN policy)");
			}
			this.metrics.elicitationDuration(definition.name(), definition.elicitationStrategy().name(),
					outcome.name(), Duration.ZERO);
			return Mono.just(LegacyElicitationSupport.instruction(skill));
		}

		String requestId = null;
		String challengeHash = null;
		if (definition.elicitationStrategy() == ElicitationStrategy.URL_REDIRECT) {
			if (this.urlVerifier == null) {
				return Mono.error(new IllegalStateException("URL_REDIRECT requires a UrlElicitationVerifier bean"));
			}
			requestId = LegacyElicitationSupport.newRequestId();
		}
		if (definition.elicitationStrategy() == ElicitationStrategy.CHALLENGE_TEXT_FORM) {
			String expected = LegacyElicitationSupport.stringArgument(request.arguments(),
					definition.challengeFieldName());
			if (expected == null || expected.isBlank()) {
				return Mono.just(LegacyElicitationSupport
						.error("Missing required argument: " + definition.challengeFieldName()));
			}
			challengeHash = SkillAuditLogger.sha256(expected);
		}

		var elicitationRequest = LegacyElicitationSupport.elicitationRequest(definition, requestId);
		String finalRequestId = requestId;
		String finalChallengeHash = challengeHash;
		return exchange.createElicitation(elicitationRequest).timeout(this.timeout)
				.flatMap(result -> complete(definition, skill, principal, result, finalRequestId, finalChallengeHash,
						startNanos))
				.onErrorResume(TimeoutException.class, ex -> Mono.just(LegacyElicitationSupport.cancelled(definition,
						ElicitationOutcome.TIMEOUT, this.metrics, this.auditLogger, startNanos)))
				.onErrorResume(ex -> Mono.just(LegacyElicitationSupport.cancelled(definition,
						ElicitationOutcome.CANCELLED, this.metrics, this.auditLogger, startNanos)));
	}

	private Mono<CallToolResult> complete(SkillDefinition definition, LoadedSkill skill, SkillPrincipal principal,
			ElicitResult result, @Nullable String requestId, @Nullable String challengeHash, long startNanos) {
		if (definition.elicitationStrategy() == ElicitationStrategy.URL_REDIRECT) {
			if (result.action() != ElicitResult.Action.ACCEPT) {
				return Mono.just(LegacyElicitationSupport.cancelled(definition,
						result.action() == ElicitResult.Action.DECLINE ? ElicitationOutcome.DECLINED
								: ElicitationOutcome.CANCELLED,
						this.metrics, this.auditLogger, startNanos));
			}
			return Mono.fromCallable(() -> this.urlVerifier.verify(requestId, principal))
					.subscribeOn(Schedulers.boundedElastic()).map(verification -> {
						if (!verification.completed()) {
							return LegacyElicitationSupport.cancelled(definition, ElicitationOutcome.CANCELLED,
									this.metrics, this.auditLogger, startNanos);
						}
						if (!verification.userMatches()) {
							return LegacyElicitationSupport.cancelled(definition, ElicitationOutcome.URL_USER_MISMATCH,
									this.metrics, this.auditLogger, startNanos);
						}
						return LegacyElicitationSupport.accepted(definition, skill, this.metrics, this.auditLogger,
								startNanos);
					});
		}
		ElicitationOutcome outcome = ElicitationDecisions.decide(result.action().name(), result.content(), definition,
				challengeHash);
		if (outcome.isAccepted()) {
			return Mono.just(LegacyElicitationSupport.accepted(definition, skill, this.metrics, this.auditLogger,
					startNanos));
		}
		return Mono.just(LegacyElicitationSupport.cancelled(definition, outcome, this.metrics, this.auditLogger,
				startNanos));
	}
}