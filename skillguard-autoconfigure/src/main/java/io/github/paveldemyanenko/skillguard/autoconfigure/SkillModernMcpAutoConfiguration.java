package io.github.paveldemyanenko.skillguard.autoconfigure;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;

import io.github.paveldemyanenko.skillguard.audit.SkillAuditLogger;
import io.github.paveldemyanenko.skillguard.core.PublicationMode;
import io.github.paveldemyanenko.skillguard.core.SkillPrincipalResolver;
import io.github.paveldemyanenko.skillguard.core.SkillRegistry;
import io.github.paveldemyanenko.skillguard.elicitation.ElicitationStrategy;
import io.github.paveldemyanenko.skillguard.elicitation.ModernMrtrElicitationHandler;
import io.github.paveldemyanenko.skillguard.elicitation.OperationContextSanitizer;
import io.github.paveldemyanenko.skillguard.elicitation.RotatingRequestStateCodec;
import io.github.paveldemyanenko.skillguard.elicitation.UrlElicitationVerifier;
import io.github.paveldemyanenko.skillguard.metrics.SkillMetrics;
import io.github.paveldemyanenko.skillguard.nativeext.AsyncSkillResourceRepository;
import io.github.paveldemyanenko.skillguard.nativeext.AsyncSkillToolRepository;
import io.github.paveldemyanenko.skillguard.nativeext.NativeSkillsFeature;
import io.github.paveldemyanenko.skillguard.nativeext.NativeSkillsServerCustomizer;
import io.github.paveldemyanenko.skillguard.nativeext.SkillChangeNotifier;
import io.github.paveldemyanenko.skillguard.nativeext.SkillResourceAccess;
import io.github.paveldemyanenko.skillguard.nativeext.SkillResourceRepository;
import io.github.paveldemyanenko.skillguard.nativeext.SkillToolRepository;
import io.modelcontextprotocol.json.McpJsonDefaults;
import io.modelcontextprotocol.json.McpJsonMapper;
import io.modelcontextprotocol.modern.server.HmacRequestStateCodec;
import io.modelcontextprotocol.modern.server.McpServer;
import io.modelcontextprotocol.modern.server.RequestStateCodec;
import io.modelcontextprotocol.modern.server.feature.McpAsyncResourceRepository;
import io.modelcontextprotocol.modern.server.feature.McpAsyncTool;
import io.modelcontextprotocol.modern.server.feature.McpAsyncToolRepository;
import io.modelcontextprotocol.modern.server.feature.McpChangeFeed;
import io.modelcontextprotocol.modern.server.feature.McpSyncResourceRepository;
import io.modelcontextprotocol.modern.server.feature.McpSyncTool;
import io.modelcontextprotocol.modern.server.feature.McpSyncToolRepository;
import org.springframework.ai.mcp.customizer.McpServerCustomizer;
import org.springframework.ai.mcp.modern.AsyncResourceRegistration;
import org.springframework.ai.mcp.modern.AsyncResourceTemplateRegistration;
import org.springframework.ai.mcp.modern.InMemoryAsyncResourceRepository;
import org.springframework.ai.mcp.modern.InMemoryAsyncToolRepository;
import org.springframework.ai.mcp.modern.InMemorySyncResourceRepository;
import org.springframework.ai.mcp.modern.InMemorySyncToolRepository;
import org.springframework.ai.mcp.modern.SyncResourceRegistration;
import org.springframework.ai.mcp.modern.SyncResourceTemplateRegistration;
import org.springframework.ai.mcp.server.common.autoconfigure.McpServerModernAutoConfiguration;
import org.springframework.ai.mcp.server.common.autoconfigure.properties.McpServerModernProperties;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Conditional;
import org.springframework.context.annotation.Configuration;

/**
 * Auto-configuration for the Modern MCP protocol 2026-07-28: stateless MRTR Elicitation,
 * the native io.modelcontextprotocol/skills extension, requestState protection with key
 * rotation and fail-fast secret validation.
 */
@AutoConfiguration(after = SkillStarterAutoConfiguration.class, before = McpServerModernAutoConfiguration.class)
@ConditionalOnClass({ McpServer.class, McpServerCustomizer.class, McpServerModernProperties.class })
@ConditionalOnProperty(prefix = "spring.ai.mcp.server", name = "protocol", havingValue = "MODERN")
@ConditionalOnBean(SkillRegistry.class)
public class SkillModernMcpAutoConfiguration {

	private static final Duration DEFAULT_REQUEST_STATE_TTL = Duration.ofMinutes(5);

	@Bean
	@ConditionalOnMissingBean
	public SkillAuditLogger skillAuditLogger() {
		return new SkillAuditLogger();
	}

	/**
	 * requestState codec with key rotation and principal binding.
	 * Fail-fast: the secret is mandatory and at least 32 bytes — without it the platform
	 * generates a random per-process key, which is unacceptable in a cluster.
	 */
	@Bean
	@ConditionalOnMissingBean(RequestStateCodec.class)
	public RequestStateCodec skillRequestStateCodec(McpServerModernProperties modernProperties,
			SkillStarterProperties properties, SkillPrincipalResolver principalResolver) {
		String secret = modernProperties.getRequestStateSecret();
		byte[] key = requireValidSecret(secret, "spring.ai.mcp.server.modern.request-state-secret");
		Duration ttl = modernProperties.getRequestStateTtl() != null ? modernProperties.getRequestStateTtl()
				: DEFAULT_REQUEST_STATE_TTL;
		if (ttl.isZero() || ttl.isNegative()) {
			throw new IllegalStateException("spring.ai.mcp.server.modern.request-state-ttl must be positive");
		}
		McpJsonMapper jsonMapper = McpJsonDefaults.getMapper();
		List<RequestStateCodec> delegates = new ArrayList<>();
		delegates.add(hmacCodec(key, ttl, principalResolver, jsonMapper));
		for (String previous : properties.getModern().getRequestStatePreviousSecrets()) {
			delegates.add(hmacCodec(requireValidSecret(previous, "mcp.skill.modern.request-state-previous-secrets"),
					ttl, principalResolver, jsonMapper));
		}
		return new RotatingRequestStateCodec(delegates);
	}

	@Bean
	@ConditionalOnMissingBean
	public ModernMrtrElicitationHandler modernMrtrElicitationHandler(SkillRegistry registry,
			SkillPrincipalResolver principalResolver, OperationContextSanitizer sanitizer,
			RequestStateCodec requestStateCodec, SkillMetrics metrics, SkillAuditLogger auditLogger,
			ObjectProvider<UrlElicitationVerifier> urlVerifier) {
		UrlElicitationVerifier verifier = urlVerifier.getIfAvailable();
		boolean urlRequired = registry.findAll().stream()
				.anyMatch(definition -> definition.elicitationStrategy() == ElicitationStrategy.URL_REDIRECT);
		if (urlRequired && verifier == null) {
			throw new IllegalStateException("URL_REDIRECT skills require a UrlElicitationVerifier bean");
		}
		return new ModernMrtrElicitationHandler(registry, principalResolver, sanitizer, requestStateCodec,
				McpJsonDefaults.getMapper(), metrics, auditLogger, verifier);
	}

	@Bean
	@ConditionalOnMissingBean
	public SkillResourceAccess skillResourceAccess(SkillRegistry registry) {
		return new SkillResourceAccess(registry);
	}

	@Bean
	@Conditional(NativePublicationCondition.class)
	@ConditionalOnMissingBean
	public NativeSkillsFeature nativeSkillsFeature(SkillRegistry registry, SkillPrincipalResolver principalResolver) {
		return new NativeSkillsFeature(registry, principalResolver, McpJsonDefaults.getMapper());
	}

	@Bean
	@Conditional(NativePublicationCondition.class)
	public McpServerCustomizer<McpServer.Builder> nativeSkillsServerCustomizer(NativeSkillsFeature feature) {
		return new NativeSkillsServerCustomizer(feature);
	}

	/** Notify subscribers about list changes (subscriptions/listen). */
	@Bean
	public SkillChangeNotifier skillChangeNotifier(SkillRegistry registry, McpChangeFeed changeFeed) {
		return new SkillChangeNotifier(registry, changeFeed);
	}

	private static HmacRequestStateCodec hmacCodec(byte[] key, Duration ttl, SkillPrincipalResolver resolver,
			McpJsonMapper jsonMapper) {
		return HmacRequestStateCodec.builder().key(key).ttl(ttl).jsonMapper(jsonMapper)
				.principalExtractor(transportContext -> resolver.resolve(transportContext).id()).build();
	}

	private static byte[] requireValidSecret(String secret, String property) {
		if (secret == null || secret.isBlank()) {
			throw new IllegalStateException(property + " is required in Modern mode");
		}
		byte[] key = secret.getBytes(StandardCharsets.UTF_8);
		if (key.length < 32) {
			throw new IllegalStateException(property + " must be at least 32 bytes; it is " + key.length);
		}
		return key;
	}

	/** Sync repositories (spring.ai.mcp.server.type=SYNC, default). */
	@Configuration(proxyBeanMethods = false)
	@ConditionalOnProperty(prefix = "spring.ai.mcp.server", name = "type", havingValue = "SYNC",
			matchIfMissing = true)
	@Conditional(ToolFallbackCondition.class)
	static class SyncRepositoriesConfiguration {

		@Bean
		@ConditionalOnMissingBean(McpSyncToolRepository.class)
		McpSyncToolRepository skillToolRepository(ObjectProvider<List<McpSyncTool>> hostTools,
				McpChangeFeed changeFeed, McpServerModernProperties modernProperties, SkillRegistry registry,
				SkillPrincipalResolver principalResolver, ModernMrtrElicitationHandler handler,
				SkillStarterProperties properties) {
			InMemorySyncToolRepository delegate = InMemorySyncToolRepository.builder()
					.tools(hostTools.stream().flatMap(Collection::stream).toList())
					.changeBroadcaster(changeFeed).pageSize(modernProperties.getPageSize()).build();
			return new SkillToolRepository(delegate, registry, principalResolver, handler,
					properties.getMaxContextLength());
		}

		@Bean
		@ConditionalOnMissingBean(McpSyncResourceRepository.class)
		McpSyncResourceRepository skillResourceRepository(ObjectProvider<List<SyncResourceRegistration>> hostResources,
				ObjectProvider<List<SyncResourceTemplateRegistration>> hostTemplates, McpChangeFeed changeFeed,
				McpServerModernProperties modernProperties, SkillResourceAccess access,
				SkillPrincipalResolver principalResolver, SkillStarterProperties properties) {
			InMemorySyncResourceRepository delegate = InMemorySyncResourceRepository.builder()
					.resources(hostResources.stream().flatMap(Collection::stream).toList())
					.resourceTemplates(hostTemplates.stream().flatMap(Collection::stream).toList())
					.changeBroadcaster(changeFeed).pageSize(modernProperties.getPageSize()).build();
			if (properties.getPublicationMode() == PublicationMode.TOOL_FALLBACK_ONLY) {
				return delegate;
			}
			return new SkillResourceRepository(delegate, access, principalResolver);
		}
	}

	/** Async repositories (spring.ai.mcp.server.type=ASYNC). */
	@Configuration(proxyBeanMethods = false)
	@ConditionalOnProperty(prefix = "spring.ai.mcp.server", name = "type", havingValue = "ASYNC")
	@Conditional(ToolFallbackCondition.class)
	static class AsyncRepositoriesConfiguration {

		@Bean
		@ConditionalOnMissingBean(McpAsyncToolRepository.class)
		McpAsyncToolRepository skillAsyncToolRepository(ObjectProvider<List<McpAsyncTool>> hostTools,
				McpChangeFeed changeFeed, McpServerModernProperties modernProperties, SkillRegistry registry,
				SkillPrincipalResolver principalResolver, ModernMrtrElicitationHandler handler,
				SkillStarterProperties properties) {
			InMemoryAsyncToolRepository delegate = InMemoryAsyncToolRepository.builder()
					.tools(hostTools.stream().flatMap(Collection::stream).toList())
					.changeBroadcaster(changeFeed).pageSize(modernProperties.getPageSize()).build();
			return new AsyncSkillToolRepository(delegate, registry, principalResolver, handler,
					properties.getMaxContextLength());
		}

		@Bean
		@ConditionalOnMissingBean(McpAsyncResourceRepository.class)
		McpAsyncResourceRepository skillAsyncResourceRepository(
				ObjectProvider<List<AsyncResourceRegistration>> hostResources,
				ObjectProvider<List<AsyncResourceTemplateRegistration>> hostTemplates, McpChangeFeed changeFeed,
				McpServerModernProperties modernProperties, SkillResourceAccess access,
				SkillPrincipalResolver principalResolver, SkillStarterProperties properties) {
			InMemoryAsyncResourceRepository delegate = InMemoryAsyncResourceRepository.builder()
					.resources(hostResources.stream().flatMap(Collection::stream).toList())
					.resourceTemplates(hostTemplates.stream().flatMap(Collection::stream).toList())
					.changeBroadcaster(changeFeed).pageSize(modernProperties.getPageSize()).build();
			if (properties.getPublicationMode() == PublicationMode.TOOL_FALLBACK_ONLY) {
				return delegate;
			}
			return new AsyncSkillResourceRepository(delegate, access, principalResolver);
		}
	}
}