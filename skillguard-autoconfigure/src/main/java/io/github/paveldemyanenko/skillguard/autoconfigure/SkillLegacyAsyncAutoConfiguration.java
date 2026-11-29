package io.github.paveldemyanenko.skillguard.autoconfigure;

import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

import io.github.paveldemyanenko.skillguard.audit.SkillAuditLogger;
import io.github.paveldemyanenko.skillguard.core.SkillPrincipalResolver;
import io.github.paveldemyanenko.skillguard.core.SkillRegistry;
import io.github.paveldemyanenko.skillguard.elicitation.LegacyAsyncElicitationHandler;
import io.github.paveldemyanenko.skillguard.elicitation.LegacyAsyncToolSynchronizer;
import io.github.paveldemyanenko.skillguard.elicitation.LegacyToolSpecifications;
import io.github.paveldemyanenko.skillguard.elicitation.OperationContextSanitizer;
import io.github.paveldemyanenko.skillguard.elicitation.UrlElicitationVerifier;
import io.github.paveldemyanenko.skillguard.metrics.SkillMetrics;
import io.modelcontextprotocol.server.McpAsyncServer;
import io.modelcontextprotocol.server.McpServerFeatures;
import org.springframework.ai.mcp.customizer.McpAsyncServerCustomizer;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Conditional;
import reactor.core.publisher.Mono;

/**
 * Автоконфигурация Legacy Async WebFlux (MCP 2025-06-18 / 2025-11-25):
 * fallback-инструменты с Elicitation через McpAsyncServerExchange, без блокировок event loop.
 */
@AutoConfiguration(after = SkillStarterAutoConfiguration.class)
@ConditionalOnClass({ McpAsyncServer.class, McpAsyncServerCustomizer.class })
@Conditional(LegacyToolFallbackCondition.class)
@ConditionalOnBean(SkillRegistry.class)
@ConditionalOnProperty(prefix = "spring.ai.mcp.server", name = "type", havingValue = "ASYNC")
public class SkillLegacyAsyncAutoConfiguration {

	@Bean
	@ConditionalOnMissingBean
	public SkillAuditLogger skillAuditLogger() {
		return new SkillAuditLogger();
	}

	@Bean
	@ConditionalOnMissingBean
	public LegacyAsyncElicitationHandler legacyAsyncElicitationHandler(SkillRegistry registry,
			SkillPrincipalResolver principalResolver, OperationContextSanitizer sanitizer, SkillMetrics metrics,
			SkillAuditLogger auditLogger, ObjectProvider<UrlElicitationVerifier> urlVerifier,
			SkillStarterProperties properties) {
		return new LegacyAsyncElicitationHandler(registry, principalResolver, sanitizer, metrics, auditLogger,
				urlVerifier.getIfAvailable(), properties.getElicitationTimeout(),
				properties.getOnElicitationUnsupported());
	}

	@Bean
	public List<McpServerFeatures.AsyncToolSpecification> skillLegacyAsyncTools(SkillRegistry registry,
			LegacyAsyncElicitationHandler handler, SkillStarterProperties properties) {
		return registry.findAll().stream()
				.map(definition -> LegacyToolSpecifications.async(definition, handler,
						properties.getMaxContextLength()))
				.toList();
	}

	@Bean
	public McpAsyncServerCustomizer skillLegacyAsyncServerCustomizer(SkillRegistry registry,
			SkillPrincipalResolver principalResolver) {
		return specification -> specification.addToolFilter((transportContext, tool) -> {
			Set<String> skillNames = registry.findAll().stream().map(definition -> definition.name())
					.collect(Collectors.toSet());
			if (!skillNames.contains(tool.name())) {
				return Mono.just(true);
			}
			return Mono.just(registry.getVisible(tool.name(), principalResolver.resolve(transportContext)).isPresent());
		});
	}

	@Bean
	public LegacyAsyncToolSynchronizer legacyAsyncToolSynchronizer(SkillRegistry registry,
			LegacyAsyncElicitationHandler handler, ObjectProvider<McpAsyncServer> serverProvider,
			SkillStarterProperties properties) {
		return new LegacyAsyncToolSynchronizer(registry, handler, serverProvider, properties.getMaxContextLength());
	}
}